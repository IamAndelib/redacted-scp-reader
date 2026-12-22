package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.model.headText
import app.redacted.reader.model.plainText
import app.redacted.reader.parser.css.Styles
import org.jsoup.nodes.Element

/** The license box and credit button are page information; footnote numbers are kept as numbers, not words. */
private const val LEFT_OUT =
    ".licensebox, .preview, sup.footnoteref, .page-rate-widget-box, .rate-box-with-credit-button, script, style, " +
        // The credit window's frame, the author box's button and the content warning's button.
        "$CREDIT_WINDOW_PARTS, .authorlink-wrapper > a, " +
        // The app writes its own heading and numbers for footnotes.
        ".footnotes-footer > .title, .footnote-footer > a:first-child"

/** The page's content (its `#page-content`, else its body), with the page's [styles] applied as the parser applies them. */
internal fun styledContent(html: String, styles: Styles = Styles.NONE): Element {
    val page = readHtml(html).body()
    return (page.selectFirst("#page-content") ?: page).also(styles::apply)
}

/** The words of [html] that are in none of the [blocks]. */
internal fun lostWords(html: String, blocks: List<Block>, styles: Styles = Styles.NONE): List<String> {
    val before = styledContent(html, styles).readable()
    return before.words().toMutableList().apply { blocks.flatMap { it.text().words() }.forEach(::remove) }
}

/**
 * The words of [html] missing from [blocks], beside the line naming the files before and after: those names show on
 * their cards ([neighbours]) and the page's own [title] in the bar, which the line may write in other capitals.
 */
internal fun lostBesideNeighbours(
    html: String,
    blocks: List<Block>,
    neighbours: List<String>,
    title: String,
    styles: Styles = Styles.NONE,
): List<String> {
    if (neighbours.isEmpty()) return lostWords(html, blocks, styles)
    val named = Block.Paragraph(listOf(Span.Text((neighbours + title).joinToString(" "))))
    val titleWords = title.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).toSet()
    return lostWords(html, blocks + named, styles).filterNot { it.lowercase() in titleWords }
}

/** The words of [html] that the wiki hides, which the reader leaves out on purpose; a hidden footnote list or credits window isn't one. */
internal fun hiddenWords(html: String, styles: Styles = Styles.NONE): Int {
    val page = styledContent(html, styles)
    return page.select("*").filter { it.isHidden() && it.parents().none(Element::isHidden) }
        .sumOf { hidden -> hidden.clone().apply { select(".footnotes-footer, #u-credit-view").remove() }.text().words().size }
}

/** Every block, also those inside others. */
internal fun List<Block>.everyBlock(): List<Block> = flatMap { listOf(it) + it.children().everyBlock() }

/** The class bars and older class headers the app draws itself, so the word check leaves out their words. */
internal fun readableBars(page: Element): Int = page.select(".anom-bar-container").count { shown(it) && classBar(it) != null } +
    page.select("div.scale").count { shown(it) && classScale(it) != null }

/** Not hidden on the page, by itself or by a box around it. */
private fun shown(element: Element) = !element.isHidden() && element.parents().none(Element::isHidden)

internal fun Block.hasUnsupported(): Boolean = this is Block.Unsupported || children().any { it.hasUnsupported() }

/** What kinds of parts couldn't be converted, by their outer tag and first class, such as `div.anom-bar-container`. */
internal fun Block.unsupportedKinds(): Set<String> = if (this is Block.Unsupported) {
    setOf(
        readHtml(html).body().children().firstOrNull()?.let { it.tagName() + (it.classNames().firstOrNull()?.let { c -> ".$c" } ?: "") }
            ?: "text",
    )
} else {
    children().flatMap { it.unsupportedKinds() }.toSet()
}

internal fun List<Block>.pictures(): List<Block.Image> = flatMap { listOfNotNull(it as? Block.Image) + it.children().pictures() }

/** How many quotes, lists and folds are inside each other. */
internal fun List<Block>.depth(): Int = maxOfOrNull { if (it.children().isEmpty()) 0 else 1 + it.children().depth() } ?: 0

private fun Element.readable(): String {
    select(LEFT_OUT).remove()
    // A picture splits the words around it, as the page shows them; the parser makes it a block of its own. A user's
    // small picture belongs to their name.
    select("img").filter { img -> img.parents().none { it.hasClass("printuser") } }.forEach { it.before(" ").after(" ") }
    // An inline tag that holds a block or a picture is a block of its own in the parser: its words don't run into the
    // words beside it.
    select("*").filter { it.holdsBlock() }.forEach { it.before(" ").after(" ") }
    // What the wiki hides is left out on purpose (counted by [hiddenWords]); a hidden footnote list or credits window still counts.
    select("*").filter { it.isHidden() }.forEach { hidden ->
        hidden.select(".footnotes-footer, #u-credit-view").forEach(hidden::before)
        hidden.remove()
    }
    // A class bar that was read is shown as the class tiles, with the app's own labels. A word the tiles don't keep stays.
    select(".anom-bar-container").forEach { bar ->
        classBar(bar)?.let {
            bar.after(" " + bar.select(".class-text").map { it.text() }.filterNot(it::keeps).joinToString(" ") + " ").remove()
        }
    }
    select("div.scale").forEach { scale ->
        classScale(scale)?.let {
            scale.after(" " + scale.select(".obj-text").map { it.text() }.filterNot(it::keeps).joinToString(" ") + " ").remove()
        }
    }
    // A list fold's "show" and "hide" links touch each other; the app shows them as two labels.
    select(".colmod-link-top a").forEach { it.after(" ") }
    // A list fold's link at its end closes it again, with the same words as its labels; the app's fold has its own.
    select(".colmod-block").forEach { fold ->
        val labels = fold.select(".colmod-link-top a").map { it.text().words() }
        fold.select(".colmod-link-end").filter { it.text().words() in labels }.forEach { it.remove() }
    }
    // Some folded sections have the same "close" link above and below the text. The app keeps one.
    select(".collapsible-block-unfolded").forEach { section ->
        val links = section.children().filter { it.hasClass("collapsible-block-unfolded-link") }
        links.drop(1).filter { it.text() == links.first().text() }.forEach { it.remove() }
    }
    return text()
}

/** Whether the tiles show this word of the bar; words that say nothing is given count as kept. */
private fun app.redacted.reader.model.Acs.keeps(word: String): Boolean {
    val w = word.trim().lowercase().replace("ised", "ized")
    val shown = listOfNotNull(
        containment.name,
        containmentName,
        secondaryClass,
        disruption?.name,
        disruptionName,
        risk?.name,
        riskName,
    ).map {
        it.lowercase()
    }
    return w in shown || w.isEmpty() || w.startsWith("{$") || w in setOf("none", "null", "n/a", "na", "-", "—")
}

/** The parser's inline tags: one of these that holds any other tag is read as a block. A user's name stays inline. */
private val INLINE_TAGS = setOf(
    "a", "abbr", "b", "big", "br", "cite", "code", "del", "em", "font", "i", "ins", "kbd", "mark", "q", "s", "small", "span",
    "strong", "sub", "sup", "tt", "u", "wbr",
)

private fun Element.holdsBlock(): Boolean = normalName() in INLINE_TAGS && !isUserName() &&
    select("*").any { it.normalName() !in INLINE_TAGS && it.parents().none(Element::isUserName) }

private fun String.words() = split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

private fun Block.children(): List<Block> = when (this) {
    is Block.Quote -> blocks
    is Block.ListBlock -> items.flatten()
    is Block.Collapsible -> blocks
    is Block.Table -> rows.flatten().flatMap { it.blocks }
    is Block.Tabs -> tabs.flatMap { it.blocks }
    is Block.Footnotes -> notes.flatMap { it.more }
    is Block.Clipping -> body
    else -> emptyList()
}

internal fun Block.text(): String = when (this) {
    is Block.Heading -> spans.plainText()
    is Block.Paragraph -> spans.plainText()
    is Block.Image -> caption.plainText()
    is Block.Unsupported -> readHtml(html).body().readable()
    is Block.Collapsible -> "$showLabel $hideLabel"
    is Block.Code -> text
    is Block.Tabs -> tabs.joinToString(" ") { it.title }
    is Block.Footnotes -> notes.joinToString(" ") { it.spans.plainText() }
    is Block.Log -> plainText()
    is Block.Clipping -> headText()
    else -> ""
} + children().joinToString("") { " " + it.text() }
