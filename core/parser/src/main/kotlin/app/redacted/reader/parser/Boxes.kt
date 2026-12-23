package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.parser.css.COUNTED
import app.redacted.reader.parser.css.PLACED
import org.jsoup.nodes.Element

/** Boxes that only hold other parts: what is in one the reader knows nothing about is read as it stands. */
internal val GENERAL_BOXES = setOf(
    "section", "article", "aside", "header", "footer", "main", "nav", "figure", "figcaption", "center", "span", "font",
)

/**
 * A box of a kind the reader doesn't know shows what is in it. It is offered from the original when the page moves it
 * out of reading order, or numbers something in it with a counter the reader can't count.
 */
internal fun WikidotParser.generalBox(box: Element): List<Block> = when {
    box.leadsToTop() -> emptyList()
    box.hasAttr(PLACED) || box.selectFirst("[$COUNTED]") != null -> offered(box)
    else -> blocks(box)
}

/** A button that floats over the page and leads to its top: the app's bar has one. */
internal fun Element.leadsToTop(): Boolean {
    val link: Element = if (hasAttr(PLACED)) selectFirst("a[href=#page-top]") ?: return false else return false
    return shownText().trim() == link.shownText().trim()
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
