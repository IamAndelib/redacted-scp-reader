package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.parser.css.COUNTED
import app.redacted.reader.parser.css.PLACED
import org.jsoup.nodes.Element

/** Boxes that only hold other parts: what is in one the reader knows nothing about is read as it stands. */
private val GENERAL_BOXES = INLINE - setOf("a", "br", "wbr") + setOf(
    "section", "article", "aside", "header", "footer", "main", "nav", "figure", "figcaption", "center", "label",
)

/** Tags that show nothing by themselves, with the general boxes. */
private val BARE = setOf("div", "p", "br", "style", "script")

/**
 * A box of a kind the reader doesn't know shows what is in it. It is offered from the original when the page moves it
 * out of reading order, or numbers something in it with a counter the reader can't count.
 */
internal fun WikidotParser.generalBox(box: Element): List<Block> = when {
    box.leadsToTop() -> emptyList()
    box.selectFirst("[$COUNTED]") != null -> offered(box)
    box.hasAttr(PLACED) -> if (box.isBare()) emptyList() else offered(box)
    else -> blocks(box)
}

/** Nothing but empty boxes: no words, and no part that could show or do something. */
internal fun Element.isBare(): Boolean = !hasText() && allElements.all { it.normalName() in GENERAL_BOXES || it.normalName() in BARE }

/** A button that floats over the page and leads to its top: the app's bar has one. */
internal fun Element.leadsToTop(): Boolean {
    val link: Element = if (hasAttr(PLACED)) selectFirst("a[href=#page-top]") ?: return false else return false
    return shownText().trim() == link.shownText().trim()
}

/** Everything that isn't one of the usual parts of a page. */
internal fun WikidotParser.other(element: Element): List<Block> {
    val alone = when (element.normalName()) {
        "a" -> linkedPicture(element)
        "video", "audio", "audio-player" -> player(element)
        "pre" -> Block.Code(element.wholeText().trimEnd('\n'))
        else -> null
    }
    return when {
        alone != null -> listOf(alone)

        // A tag that no browser knows is only what it holds.
        element.normalName() in GENERAL_BOXES || !element.tag().isKnownTag -> generalBox(element)

        else -> offered(element)
    }
}

/** Code as it was typed: every line and space, without the wiki's colours. Text that is only set in its box is text. */
internal fun WikidotParser.code(box: Element): List<Block> {
    val pre: Element = box.selectFirst("pre") ?: return generalBox(box)
    return listOf(Block.Code(pre.wholeText().trimEnd('\n')))
}

/** A list of terms: each in bold, and what it means under it. */
internal fun WikidotParser.terms(list: Element): List<Block> = list.children().flatMap { part ->
    if (part.normalName() == "dt") blocks(part).map(::bold) else blocks(part)
}

private fun bold(block: Block): Block =
    if (block is Block.Paragraph && block.spans.singleOrNull() !is Span.Bold) Block.Paragraph(listOf(Span.Bold(block.spans))) else block
