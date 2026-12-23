package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Footnote
import app.redacted.reader.model.Span
import app.redacted.reader.model.Tab
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/** A fold made of a list: its two links say "show" and "hide", its content box holds the rest. */
internal fun WikidotParser.listFold(fold: Element): Block {
    val links = fold.select(".colmod-link-top a")
    val content: Element = fold.selectFirst(".colmod-content") ?: return withheld(fold)
    if (links.size != 2) return withheld(fold)
    return Block.Collapsible(links[0].text().trim(), links[1].text().trim(), blocks(content), fold.loginBefore())
}

/**
 * A row of tabs, each with its name and what it shows. If names and contents don't pair up, it is kept whole. What
 * the box holds besides (a tab set left open swallows what follows it) comes after the tabs.
 */
internal fun WikidotParser.tabs(view: Element): List<Block> {
    val nav = view.selectFirst("ul.yui-nav")
    val content: Element? = view.selectFirst("div.yui-content")
    val names = nav?.children()?.map { it.text().trim() }.orEmpty()
    val contents = content?.children().orEmpty()
    if (names.isEmpty() || names.size != contents.size) return listOf(withheld(view))
    val besides = view.childNodes().filter { it != nav && it != content }
    return listOf(Block.Tabs(names.zip(contents) { name, content -> Tab(name, blocks(content)) })) + blocks(besides)
}

/** What a box marked as the credit area holds besides the credits and the rating, such as a reading time. */
internal fun WikidotParser.besidesCredits(box: Element): List<Block> {
    val rest =
        box.clone().apply {
            select("#u-credit-view, .rate-box-with-credit-button, .page-rate-widget-box, .creditButton").remove()
        }
    return if (rest.shownText().any(Char::isLetterOrDigit)) blocks(rest) else emptyList()
}

/** The window that a page's credit button opens: what is in it, without its buttons, title and vote counts. */
internal fun WikidotParser.creditView(view: Element): List<Block> {
    val box = view.selectFirst(".modalbox")?.clone() ?: return listOf(withheld(view))
    box.select(CREDIT_WINDOW_PARTS).remove()
    // Each part of the credits is only a frame around its text.
    box.select("div.credit").forEach { it.unwrap() }
    // The rules that framed the window's title and end.
    box
        .children()
        .filter { it.normalName() == "hr" && (it.previousElementSibling() == null || it.nextElementSibling() == null) }
        .forEach { it.remove() }
    return blocks(box)
}

/** The number of the [index]th note in the page's footnote list: from its id, else its place. */
internal fun Element.footnoteNumber(index: Int): Int = id().removePrefix("footnote-").toIntOrNull() ?: (index + 1)

/** The notes at the foot of a page. The page's own heading ("Footnotes") is left to the app. */
internal fun WikidotParser.footnotes(footer: Element): Block {
    val notes = footer.children().filter { it.hasClass("footnote-footer") }.mapIndexed { index, note ->
        val number = note.footnoteNumber(index)
        val copy = note.clone()
        // Each note starts with its number, linked back to the text, and ". ".
        val first = copy.childNodes().firstOrNull { it !is TextNode || !it.isBlank }
        if (first is Element && first.normalName() == "a" && first.text().trim() == number.toString()) {
            val after = first.nextSibling()
            first.remove()
            if (after is TextNode) after.text(after.text().replaceFirst(Regex("""^\s*\.\s*"""), ""))
        }
        footnote(number, blocks(copy))
    }
    return if (notes.isEmpty()) withheld(footer) else Block.Footnotes(notes)
}

/** A note made of what it holds: its words go into its line, and a list or a picture in it follows them. */
internal fun footnote(number: Int, parts: List<Block>): Footnote {
    val words = parts.takeWhile { it is Block.Paragraph }.map { (it as Block.Paragraph).spans }
    return Footnote(
        number,
        words.flatMapIndexed { at, line -> (if (at > 0) listOf(Span.LineBreak) else emptyList()) + line },
        parts.drop(words.size),
    )
}

/**
 * A folded section. A closed label that is more than its link (a whole notice, such as "access restricted") is shown
 * before the fold, and what an open label says besides its link leads what is inside.
 */
internal fun WikidotParser.collapsible(element: Element): List<Block> {
    // Some folds lack the box around their content; the text then sits next to the links.
    val parts = element.selectFirst(".collapsible-block-content") != null ||
        (element.selectFirst(".collapsible-block-folded") != null && element.selectFirst(".collapsible-block-unfolded") != null)
    if (!parts) return listOf(withheld(element))
    val closed = element.selectFirst(".collapsible-block-folded")
    val open = element.selectFirst(".collapsible-block-unfolded-link")
    val showLabel = closed?.selectFirst(".collapsible-block-link")?.text().orEmpty()
    val hideLabel = open?.selectFirst(".collapsible-block-link")?.text() ?: if (open != null) showLabel else ""
    val fold = Block.Collapsible(
        showLabel = showLabel,
        hideLabel = hideLabel,
        blocks = (if (open != null) besidesLink(open, keepLink = false) else emptyList()) + blocks(collapsibleContent(element)),
        login = element.loginBefore(),
    )
    return (if (closed != null) besidesLink(closed, keepLink = true) else emptyList()) + fold
}

/** What a fold's label says besides its link, with the link's words kept as plain words or left out; nothing if it says only that. */
internal fun WikidotParser.besidesLink(label: Element, keepLink: Boolean): List<Block> {
    val bare = label.clone().apply { select(".collapsible-block-link").remove() }
    if (bare.shownText().none(Char::isLetterOrDigit)) return emptyList()
    val rest = label.clone()
    if (keepLink) rest.select(".collapsible-block-link").unwrap() else rest.select(".collapsible-block-link").remove()
    return blocks(rest)
}

/** Everything but the links. A tag closed in the wrong place can leave text beside the content box. */
internal fun WikidotParser.collapsibleContent(element: Element): List<Node> = element.childNodes().flatMap { node ->
    when {
        node !is Element -> listOf(node)
        node.hasClass("collapsible-block-folded") || node.hasClass("collapsible-block-unfolded-link") -> emptyList()
        node.hasClass("collapsible-block-unfolded") -> collapsibleContent(node)
        node.hasClass("collapsible-block-content") -> node.childNodes()
        else -> listOf(node)
    }
}
