package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.LogLine
import app.redacted.reader.model.Login
import app.redacted.reader.model.Span
import app.redacted.reader.model.headText
import app.redacted.reader.model.plainText
import app.redacted.reader.parser.css.Styles
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/** The license box and credit button are page information; footnote numbers are kept as numbers, not words. */
private const val LEFT_OUT =
    ".licensebox, .preview, sup.footnoteref, .page-rate-widget-box, .rate-box-with-credit-button, script, style, " +
        // The credit window's frame, the author box's button and the content warning's button.
        "$CREDIT_WINDOW_PARTS, .authorlink-wrapper > a, " +
        // The summary has what the box for adults warns about.
        "$ADULT_BOX, " +
        // The app writes its own heading and numbers for footnotes.
        ".footnotes-footer > .title, .footnote-footer > a:first-child"

/** The page's content (its `#page-content`, else its body), with the page's [styles] applied as the parser applies them. */
internal fun styledContent(html: String, styles: Styles = Styles.NONE): Element {
    val page = readHtml(html).body()
    return (page.selectFirst("#page-content") ?: page).also(styles::apply)
}

/** The words of [html] that are in none of the [blocks]. */
internal fun lostWords(html: String, blocks: List<Block>, styles: Styles = Styles.NONE): List<String> {
    val page = styledContent(html, styles)
    val saidOnce = blocks.repeatedTitles(page)
    val before = page.readable()
    return before.words().toMutableList().apply { (blocks.flatMap { it.text().words() } + saidOnce).forEach(::remove) }
}

/** Lists of one title share a tab, which says it once: the words of its other copies on the [page]. */
private fun List<Block>.repeatedTitles(page: Element): List<String> {
    val titles = page.select("th").map { it.text().trim() }.groupingBy { it }.eachCount()
    return everyBlock().filterIsInstance<Block.Tabs>().filter { it.columns }.flatMap { it.tabs }.map { it.title }.distinct()
        .flatMap { title -> List((titles[title] ?: 1) - 1) { title.words() }.flatten() }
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
    page.select("div.scale, table.scale").count { shown(it) && olderHeader(it) != null }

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

/** Takes out what the page says about itself or to a browser, which the app doesn't show. */
private fun Element.dropWordsOfTheSite() {
    // The app's bar leads to the top of the page.
    select("*").filter { it.leadsToTop() }.forEach { it.remove() }
    // So does its way back to the start of a part behind a link.
    waysToOwnStart().forEach { it.remove() }
    // What a player says to a browser that can't play it.
    select("video, audio").filter { player(it) != null }.forEach { it.empty() }
    // A row of pictures without a caption keeps the name of what was never filled in.
    select(".carousel-caption").filter { it.text().startsWith("{$") }.forEach { it.empty() }
}

/** The wiki's table of contents, but only while every name in it is a heading of the page too: headings are looked for by themselves. */
private fun Element.dropOwnContents() {
    val headings = select("h1, h2, h3, h4, h5, h6").map { it.text().words() }

    // By its words, or, where a page's style writes something right behind the name, by the heading the name leads to.
    fun Element.isHeading() = text().words().let { name -> headings.any { it.take(name.size) == name } } ||
        this@dropOwnContents.getElementById(attr("href").removePrefix("#"))?.text().orEmpty().startsWithName(text())
    select("#toc").filter { list -> list.isOwnContents() && list.select("#toc-list a").all { it.isHeading() } }.forEach { it.remove() }
}

private fun String.startsWithName(name: String) = words().joinToString("").startsWith(name.words().joinToString(""))

private fun Element.readable(): String {
    // First: a heading and its name in the list have the same footnote numbers in them.
    dropOwnContents()
    // A footnote's number parts the words around it, as its mark does on screen.
    select("sup.footnoteref, .fnnum").forEach { it.before(" ").after(" ") }
    select(LEFT_OUT).remove()
    dropWordsOfTheSite()
    dropFormWords()
    // A picture splits the words around it, as the page shows them; the parser makes it a block of its own. A user's
    // small picture belongs to their name.
    select("img").filter { img -> img.parents().none { it.hasClass("printuser") } }.forEach { it.before(" ").after(" ") }
    dropSwapsWrittenTwice()
    // Words that others take the place of don't run into those others.
    select("*").filter { it.isUnderOfBefore() || it.parent()?.swapInside()?.under === it }.forEach { it.before(" ").after(" ") }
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
    select("table.scale").forEach { header ->
        classTable(header)?.let {
            val said = header.select("h1").last()!!.text().substringAfter(":").split(" ") + header.select(".class1 h1").last()!!.text()
            header.after(" " + said.filterNot(it::keeps).joinToString(" ") + " ").remove()
        }
    }
    dropFoldWords()
    return text()
}

/** Labels of folds that the app shows once, or has its own for. */
private fun Element.dropFoldWords() {
    // A list fold's "show" and "hide" links touch each other; the app shows them as two labels.
    select(".colmod-link-top a").forEach { it.after(" ") }
    // A list fold's link at its end closes it again, with the same words as its labels; the app's fold has its own.
    select(".colmod-block").forEach { fold ->
        val labels = fold.select(".colmod-link-top a").map { it.text().words() }
        fold.select(".colmod-link-end").filter { it.text().words() in labels || it.text().startsWith("{$") }.forEach { it.remove() }
    }
    // Some folded sections have the same "close" link above and below the text. The app keeps one.
    select(".collapsible-block-unfolded").forEach { section ->
        val links = section.children().filter { it.hasClass("collapsible-block-unfolded-link") }
        links.drop(1).filter { it.text() == links.first().text() }.forEach { it.remove() }
    }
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
        access,
    ).plus(formerly).map {
        it.lowercase()
    }
    return w in shown || w.isEmpty() || w.startsWith("{$") || w in setOf("none", "null", "n/a", "na", "-", "—")
}

/** An inline tag that holds any other tag is read as a block by the parser. A user's name stays inline. */
private fun Element.holdsBlock(): Boolean = normalName() in INLINE && !isUserName() &&
    select("*").any { it.normalName() !in INLINE && it.parents().none(Element::isUserName) }

private fun String.words() = split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

private fun Block.children(): List<Block> = when (this) {
    is Block.Quote -> blocks
    is Block.Notice -> blocks
    is Block.Framed -> blocks
    is Block.Compare -> listOf(first, second)
    is Block.PictureRow -> pictures
    is Block.ListBlock -> items.flatten()
    is Block.Collapsible -> blocks
    is Block.Table -> rows.flatten().flatMap { it.blocks }
    is Block.Tabs -> tabs.flatMap { it.blocks }
    is Block.Footnotes -> notes.flatMap { it.more }
    is Block.Clipping -> body
    else -> emptyList()
}

internal fun Block.text(): String = when (this) {
    is Block.Heading -> spans.shownText()
    is Block.Notice -> title.shownText()
    is Block.Paragraph -> spans.shownText()
    is Block.Image -> caption.shownText()
    is Block.Compare -> caption.shownText()
    is Block.PictureRow -> caption.shownText()
    is Block.Unsupported -> readHtml(html).body().readable()
    is Block.Collapsible -> "${login?.words().orEmpty()} $showLabel $hideLabel"
    is Block.Code -> text
    is Block.Tabs -> tabs.joinToString(" ") { it.title }
    is Block.Footnotes -> notes.joinToString(" ") { it.spans.shownText() }
    is Block.Log -> parted().plainText()
    is Block.Clipping -> headText()
    else -> ""
} + children().joinToString("") { " " + it.text() }

/** What a form says that isn't the page's: a list of choices before one is made, and the button the app has its own for. */
private fun Element.dropFormWords() {
    select(".mailform-box option[value=\"\"]").remove()
    select("div").filter { it.isLoginOfFold() }.forEach { it.select(BUTTON).remove() }
}

private fun Login.words() = title + fields.joinToString("") { " ${it.name} ${it.value}" }

/** The text of [Span]s, where a footnote's number parts the words around it, as its mark does on screen. */
private fun List<Span>.shownText(): String = parted().plainText()

private fun List<Span>.parted(): List<Span> = map { span ->
    when (span) {
        is Span.FootnoteRef -> Span.Text(" ")

        is Span.Bold -> Span.Bold(span.spans.parted())

        is Span.Italic -> Span.Italic(span.spans.parted())

        is Span.Strike -> Span.Strike(span.spans.parted())

        is Span.Underline -> Span.Underline(span.spans.parted())

        is Span.Link -> Span.Link(span.href, span.spans.parted())

        // Both sides of it are words of the page.
        is Span.Swap -> Span.Bold(span.shown.parted() + Span.Text(" ") + span.under.parted() + Span.Text(" "))

        else -> span
    }
}

/** A log with its footnote numbers parting the words around them, see [shownText]. */
private fun Block.Log.parted() = copy(
    fields = fields.map { it.copy(spans = it.spans.parted()) },
    lines = lines.map { line ->
        when (line) {
            is LogLine.Said -> line.copy(speaker = line.written.shownText().ifEmpty { line.speaker }, spans = line.spans.parted())
            is LogLine.Action -> line.copy(spans = line.spans.parted())
            is LogLine.Marker -> line
        }
    },
)

/** The same other side written twice, one round the other, is read once. */
private fun Element.dropSwapsWrittenTwice() = select("*").mapNotNull { it.swapHere() }.filter { swap ->
    val whole = swap.shown.filterIsInstance<Element>().singleOrNull()
    val inner = whole?.select("*")?.filter { it !== whole }?.firstNotNullOfOrNull { it.swapHere() }
    // Nothing else may show there: only the inner swap, with the same words under it.
    inner != null && inner.under.text() == swap.under.text() && whole.text() == inner.shown.joinToString("") { it.words() } + inner.under.text()
}.forEach { it.under.remove() }

private fun Element.swapHere(): Swapped? = swapInside() ?: swapBeside()

private fun Node.words(): String = if (this is Element) text() else (this as? TextNode)?.text().orEmpty()
