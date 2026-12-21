package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Footnote
import app.redacted.reader.model.PictureCredit
import app.redacted.reader.model.Span
import app.redacted.reader.model.Tab
import app.redacted.reader.model.TableCell
import app.redacted.reader.model.plainText
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Parser

/** Real pages are up to 20 levels deep. What lies deeper than this moves up, so no page can exhaust the memory. */
private const val DEEPEST = 40

internal fun readHtml(html: String): Document = Parser.htmlParser().apply { setMaxDepth(DEEPEST) }.parseInput(html, "")

/**
 * Turns the HTML of a Wikidot page (its `#page-content`) into [Block]s.
 *
 * A first version: text, headings, quotes, lists, dividers, pictures and collapsibles. Everything else becomes
 * [Block.Unsupported], so nothing disappears without a trace.
 */
class WikidotParser(credits: List<PictureCredit> = emptyList()) {
    private val pictures = PictureIndex(credits)

    fun parse(html: String): List<Block> {
        val body = readHtml(html).body()
        return parse(body.selectFirst("#page-content") ?: body)
    }

    internal fun parse(content: Element): List<Block> {
        about.clear()
        warning = null
        val story = findLogs(blocks(content))
        // Notes by the authors (credits, thanks, licenses of pictures) are kept, folded, at the end.
        val label = warning
        return when {
            // The page's own button says to read this first; it gets the button's words.
            label != null && about.isNotEmpty() -> listOf(Block.Collapsible("+ $label", "- $label", about.toList())) + story

            label != null -> listOf(Block.Paragraph(listOf(Span.Text(label)))) + story

            about.isEmpty() -> story

            else -> story + Block.Collapsible("+ $ABOUT", "- $ABOUT", about.toList())
        }
    }

    /** What the boxes about the file say, gathered while reading the page. */
    private val about = mutableListOf<Block>()

    /** The words of the page's content warning button, which opens the same window. */
    private var warning: String? = null

    /** Wikidot puts loose text next to block elements, so runs of inline nodes are gathered into paragraphs. */
    private fun blocks(parent: Element): List<Block> = blocks(parent.childNodes())

    private fun blocks(nodes: List<Node>): List<Block> {
        val result = mutableListOf<Block>()
        val inline = mutableListOf<Node>()
        fun flush() {
            paragraph(spans(inline))?.let(result::add)
            inline.clear()
        }
        for (node in nodes) {
            if (node is Element && node.isHidden()) {
                // A footnote list the page hides still opens from its numbers, as on the wiki, and its credits window
                // is read as it would be anywhere: every file shows its authors.
                val notes = node.select(".footnotes-footer")
                if (notes.isNotEmpty()) flush()
                notes.forEach { result += footnotes(it) }
                node.select("#u-credit-view").forEach { about += creditView(it) }
            } else if (node is Element && !node.isInline()) {
                flush()
                result += block(node)
            } else {
                inline += node
            }
        }
        flush()
        return result
    }

    private fun block(element: Element): List<Block> = when (element.normalName()) {
        "p" -> blocks(element)

        "h1", "h2", "h3", "h4", "h5", "h6" ->
            if (element.holdsOnlyText()) {
                listOf(Block.Heading(element.normalName().drop(1).toInt(), spans(element.childNodes()).trimmed()))
            } else {
                listOf(withheld(element))
            }

        "hr" -> listOf(Block.Divider)

        "img" -> if (element.showsNothing()) emptyList() else listOf(picture(element))

        "blockquote" -> listOf(Block.Quote(blocks(element)))

        "ul" if element.hasClass("creditRate") -> {
            element.select("#u-credit-view").forEach { about += creditView(it) }
            besidesCredits(element)
        }

        "ul", "ol" -> listOf(Block.ListBlock(element.normalName() == "ol", items(element)))

        "div" -> div(element)

        // The wiki's rating module (the rating, a vote bar, a button to the credits): page information, like the rating.
        "table" -> if (element.classNames().any { it.startsWith("rate_t") }) emptyList() else table(element)

        // Never visible on the wiki either.
        "script", "style" -> emptyList()

        "iframe" -> listOf(video(element.attr("src")) ?: withheld(element))

        else -> offered(element)
    }

    /** Rows in the order the page shows them, from the table's head, body and foot alike. A table without cells shows nothing. */
    private fun table(table: Element): List<Block> {
        val rows = table.select("tr").filter { it.closest("table") == table && !it.isHidden() }.map { row ->
            row.children().filter { (it.normalName() == "td" || it.normalName() == "th") && !it.isHidden() }.map { cell ->
                TableCell(blocks(cell), cell.normalName() == "th", cell.span("colspan"), cell.span("rowspan"))
            }
        }.filter { it.isNotEmpty() }
        return when {
            rows.isEmpty() -> emptyList()
            else -> columnsOfLists(rows)?.let(::listOf) ?: layoutOnly(rows) ?: listOf(Block.Table(rows))
        }
    }

    /**
     * A table whose cells hold tables only lays them out (a rating box around a credit table): its cells' contents
     * follow one another, so each inner table is measured, shown and counted on its own. Null for any other table.
     */
    private fun layoutOnly(rows: List<List<TableCell>>): List<Block>? =
        rows.flatten().takeIf { cells -> cells.any { cell -> cell.blocks.any { it is Block.Table } } }?.flatMap { it.blocks }

    /**
     * A table that only sets lists side by side (More by, hubs): one row of 2 to 4 cells, maybe under a heading row,
     * each cell a list, or a bold or heading line and a list or a table. Shown as tabs, named by that line or the heading's cell
     * (else 1, 2, …). The line becomes the tab's name, so every word stays. Null for any other table.
     */
    private fun columnsOfLists(rows: List<List<TableCell>>): Block.Tabs? {
        val heading = rows.first().takeIf { rows.size == 2 && it.all(TableCell::header) }
        val cells = rows.last().takeIf { rows.size == 1 || heading != null } ?: return null
        if (cells.size !in 2..4 || (heading != null && heading.size != cells.size)) return null
        if (cells.any { it.header || it.columnSpan > 1 || it.rowSpan > 1 }) return null
        val tabs = cells.mapIndexed { i, cell ->
            val line = cell.blocks.firstOrNull()?.lineName()
            val lists = if (line != null) cell.blocks.drop(1) else cell.blocks
            val above =
                (heading?.get(i)?.blocks?.singleOrNull() as? Block.Paragraph)?.spans?.plainText()?.trim()?.takeIf { it.isNotEmpty() }
            if (heading != null && above == null) return null
            val named = above ?: line
            // A named table is a list too (a page's links with their scores); an unnamed one may be data side by side.
            if (lists.isEmpty() || lists.any { it !is Block.ListBlock && !(it is Block.Table && named != null) }) return null
            Tab(named ?: "${i + 1}", if (heading != null && line != null) cell.blocks else lists)
        }
        return Block.Tabs(tabs, columns = true)
    }

    /** The words of a heading, or of a paragraph that is all bold: a list's name. */
    private fun Block.lineName(): String? = when (this) {
        is Block.Heading -> spans.plainText().trim()

        // All bold: a plain line above a list says what it holds and stays with it.
        is Block.Paragraph ->
            spans.takeIf {
                it.any { span -> span is Span.Bold } &&
                    it.all { span -> span is Span.Bold || (span is Span.Text && span.text.isBlank()) }
            }
                ?.plainText()?.trim()

        else -> null
    }?.takeIf { it.isNotEmpty() }

    /** How many columns or rows a cell takes. Browsers read what isn't a number as one, and stop at 1000. */
    private fun Element.span(name: String) = attr(name).trim().toIntOrNull()?.takeIf { it > 0 }?.coerceAtMost(1000) ?: 1

    /** Wikidot sometimes puts a nested list or text next to the items instead of inside one. That becomes an item too. */
    private fun items(list: Element): List<List<Block>> {
        val result = mutableListOf<List<Block>>()
        val loose = mutableListOf<Node>()
        fun flush() {
            blocks(loose).takeIf { it.isNotEmpty() }?.let(result::add)
            loose.clear()
        }
        for (node in list.childNodes()) {
            if (node is Element && node.normalName() == "li") {
                flush()
                if (!node.isHidden()) result += blocks(node)
            } else {
                loose += node
            }
        }
        flush()
        return result
    }

    private fun div(element: Element): List<Block> = when {
        // Page information, not part of the story: [WikiPage] reads it.
        PAGE_INFORMATION.any(element::hasClass) -> emptyList()

        element.id() == "u-credit-view" -> {
            about += creditView(element)
            emptyList()
        }

        element.hasClass("creditRate") &&
            element.hasClass("content-warning") &&
            element.children().all { it.hasClass("content-warning-arrow") } -> {
            warning = warning ?: element.text().trim().ifEmpty { null }
            emptyList()
        }

        element.hasClass("creditRate") -> {
            element.select("#u-credit-view").forEach { about += creditView(it) }
            besidesCredits(element)
        }

        element.hasClass("authorlink-wrapper") -> {
            about += element.select(".authorbox").flatMap { box -> blocks(box.selectFirst(".authorcontent") ?: box) }
            emptyList()
        }

        // A frame the wiki draws around a fold at the top of a page: what is in it stays where it is.
        element.hasClass("info-container") -> blocks(element)

        element.hasClass("collapsible-block") -> collapsible(element)

        // Hidden on the page: it is what lists of pages show of this one.
        element.hasClass("preview") -> emptyList()

        // Frames that only give their text a look, such as an email's or a memo's.
        FRAMES.any(element::hasClass) -> blocks(element)

        element.hasClass("scp-image-block") -> listOf(image(element))

        element.hasClass("blockquote") -> listOf(Block.Quote(blocks(element)))

        element.hasClass("footnotes-footer") -> listOf(footnotes(element))

        element.hasClass("code") -> listOf(code(element))

        element.hasClass("yui-navset") -> tabs(element)

        // Pages that the wiki puts in here: what they hold is part of this one.
        element.hasClass("list-pages-box") || element.hasClass("list-pages-item") -> blocks(element)

        // The class bar's words are labels the app writes itself.
        element.hasClass("anom-bar-container") && classBar(element) != null -> listOf(Block.ClassBar(classBar(element)!!))

        element.hasClass("scale") && classScale(element) != null -> listOf(Block.ClassBar(classScale(element)!!))

        element.hasClass("colmod-block") -> listOf(listFold(element))

        element.hasClass("anom-bar-esoteric") && element.children().size == 1 && element.child(0).hasClass("anom-bar-container") ->
            div(element.child(0))

        element.classNames().isEmpty() && clipping(element) != null -> listOf(clipping(element)!!)

        element.classNames().isEmpty() || element.hasClass("footer-wikiwalk-nav") -> blocks(element)

        else -> offered(element)
    }

    /**
     * A newspaper cutting, as some pages draw one: a bordered box of centered lines, one of them very large (the
     * paper's name), and a one-row table between rules (the dateline). Null for any other box.
     */
    private fun clipping(box: Element): Block.Clipping? {
        if (!box.attr("style").contains("border", ignoreCase = true)) return null
        val lines = box.select("div.unmargined")
        val dateline = lines.firstOrNull { line -> line.selectFirst("table") != null && line.select("tr").size == 1 } ?: return null
        // The head is the lines beside the dateline; what follows in the box is the story.
        val head = dateline.parent()?.children()?.filter { it.hasClass("unmargined") && it != dateline }.orEmpty()
        if (head.any { it.selectFirst("table") != null || it.select("div.unmargined").size > 1 }) return null
        // Only a shape that is read whole: anything else is shown as it is written, where nothing gets lost.
        if (!dateline.holdsOnly("table") || dateline.selectFirst("th") != null) return null
        if (head.any { line -> line.children().isNotEmpty() && !line.holdsOnly("p") }) return null
        // A list of its own: an element is also the list of everything inside it.
        val whole = head + listOf(dateline)
        val parts = whole.map { it.elementSiblingIndex() }
        val between = dateline.parent()!!.childNodes().filter { node ->
            node.siblingIndex() in whole.minOf { it.siblingIndex() }..whole.maxOf { it.siblingIndex() } &&
                !(node is Element && node.elementSiblingIndex() in parts) && !(node is TextNode && node.isBlank)
        }
        if (between.isNotEmpty()) return null
        val before = head.filter { it.elementSiblingIndex() < dateline.elementSiblingIndex() }
        val after = head.filter { it.elementSiblingIndex() > dateline.elementSiblingIndex() }
        if (before.isEmpty()) return null
        val masthead = before.maxBy { percent(it.style("font-size")) }
        if (percent(masthead.style("font-size")) <= 200) return null
        fun lineSpans(line: Element) = line.select("p").ifEmpty { listOf(line) }.map { spans(it.childNodes()) }
            .reduce { all, next -> all + Span.Text(" ") + next }
        // Marked so the copy without them can be found; the marks go before anything else reads the page.
        whole.forEach { it.attr(HEAD, "") }
        val rest = box.clone().also { it.select("[$HEAD]").remove() }
        whole.forEach { it.removeAttr(HEAD) }
        return Block.Clipping(
            masthead = lineSpans(masthead),
            subtitle = (before - masthead).map(::lineSpans).reduceOrNull { all, next -> all + Span.Text(" ") + next }.orEmpty(),
            dateline = dateline.select("td").map { spans(it.childNodes()) }.filter { it.plainText().isNotBlank() },
            headlines = after.map(::lineSpans),
            body = blocks(rest).filterNot { it is Block.Paragraph && it.spans.plainText().isBlank() },
        )
    }

    /** Whether every child is one of [tags], with no words of its own beside them. */
    private fun Element.holdsOnly(vararg tags: String): Boolean = children().all { it.tagName() in tags } && textNodes().all { it.isBlank }

    /** Code as it was typed: every line and space, without the wiki's colours. */
    private fun code(box: Element): Block {
        val pre: Element = box.selectFirst("pre") ?: return withheld(box)
        return Block.Code(pre.wholeText().trimEnd('\n'))
    }

    /** A fold made of a list: its two links say "show" and "hide", its content box holds the rest. */
    private fun listFold(fold: Element): Block {
        val links = fold.select(".colmod-link-top a")
        val content: Element = fold.selectFirst(".colmod-content") ?: return withheld(fold)
        if (links.size != 2) return withheld(fold)
        return Block.Collapsible(links[0].text().trim(), links[1].text().trim(), blocks(content))
    }

    /**
     * A row of tabs, each with its name and what it shows. If names and contents don't pair up, it is kept whole. What
     * the box holds besides (a tab set left open swallows what follows it) comes after the tabs.
     */
    private fun tabs(view: Element): List<Block> {
        val nav = view.selectFirst("ul.yui-nav")
        val content: Element? = view.selectFirst("div.yui-content")
        val names = nav?.children()?.map { it.text().trim() }.orEmpty()
        val contents = content?.children().orEmpty()
        if (names.isEmpty() || names.size != contents.size) return listOf(withheld(view))
        val besides = view.childNodes().filter { it != nav && it != content }
        return listOf(Block.Tabs(names.zip(contents) { name, content -> Tab(name, blocks(content)) })) + blocks(besides)
    }

    /** What a box marked as the credit area holds besides the credits and the rating, such as a reading time. */
    private fun besidesCredits(box: Element): List<Block> {
        val rest =
            box.clone().apply {
                select("#u-credit-view, .rate-box-with-credit-button, .page-rate-widget-box, .creditButton").remove()
            }
        return if (rest.text().any(Char::isLetterOrDigit)) blocks(rest) else emptyList()
    }

    /** The window that a page's credit button opens: what is in it, without its buttons, title and vote counts. */
    private fun creditView(view: Element): List<Block> {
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

    /** The notes at the foot of a page. The page's own heading ("Footnotes") is left to the app. */
    private fun footnotes(footer: Element): Block {
        val notes = footer.children().filter { it.hasClass("footnote-footer") }.mapIndexed { index, note ->
            val number = note.id().removePrefix("footnote-").toIntOrNull() ?: (index + 1)
            val copy = note.clone()
            // Each note starts with its number, linked back to the text, and ". ".
            val first = copy.childNodes().firstOrNull { it !is TextNode || !it.isBlank }
            if (first is Element && first.normalName() == "a" && first.text().trim() == number.toString()) {
                val after = first.nextSibling()
                first.remove()
                if (after is TextNode) after.text(after.text().replaceFirst(Regex("""^\s*\.\s*"""), ""))
            }
            val parts = blocks(copy)
            // The words go into the line of the note; a list or a picture in it follows them.
            val words = parts.takeWhile { it is Block.Paragraph }.map { (it as Block.Paragraph).spans }
            Footnote(
                number,
                words.flatMapIndexed { at, line -> (if (at > 0) listOf(Span.LineBreak) else emptyList()) + line },
                parts.drop(words.size),
            )
        }
        return if (notes.isEmpty()) withheld(footer) else Block.Footnotes(notes)
    }

    /**
     * A folded section. A closed label that is more than its link (a whole notice, such as "access restricted") is shown
     * before the fold, and what an open label says besides its link leads what is inside.
     */
    private fun collapsible(element: Element): List<Block> {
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
        )
        return (if (closed != null) besidesLink(closed, keepLink = true) else emptyList()) + fold
    }

    /** What a fold's label says besides its link, with the link's words kept as plain words or left out; nothing if it says only that. */
    private fun besidesLink(label: Element, keepLink: Boolean): List<Block> {
        val bare = label.clone().apply { select(".collapsible-block-link").remove() }
        if (bare.text().none(Char::isLetterOrDigit)) return emptyList()
        val rest = label.clone()
        if (keepLink) rest.select(".collapsible-block-link").unwrap() else rest.select(".collapsible-block-link").remove()
        return blocks(rest)
    }

    /** Everything but the links. A tag closed in the wrong place can leave text beside the content box. */
    private fun collapsibleContent(element: Element): List<Node> = element.childNodes().flatMap { node ->
        when {
            node !is Element -> listOf(node)
            node.hasClass("collapsible-block-folded") || node.hasClass("collapsible-block-unfolded-link") -> emptyList()
            node.hasClass("collapsible-block-unfolded") -> collapsibleContent(node)
            node.hasClass("collapsible-block-content") -> node.childNodes()
            else -> listOf(node)
        }
    }

    /** A picture on its own, without the wiki's box and caption. */
    private fun picture(img: Element): Block {
        val src = img.attr("src")
        if (src.isBlank()) return withheld(img)
        return Block.Image(src, emptyList(), pictures.find(src), pictures.description(img.attr("alt"), src), shownWidth(img))
    }

    private fun image(element: Element): Block {
        val caption = element.selectFirst(".scp-image-caption")
        val picture = element.select("img").singleOrNull()
        val src = picture?.attr("src").orEmpty()
        val complete = element.text() == caption?.text().orEmpty() && caption?.holdsOnlyText(besides = "p") != false
        if (src.isBlank() || !complete) return withheld(element)
        val altText = picture?.attr("alt")?.let { pictures.description(it, src) }
        return Block.Image(
            src,
            caption?.let(::captionSpans).orEmpty(),
            pictures.find(src),
            altText,
            picture?.let(::shownWidth) ?: pixels(element.style("width")),
        )
    }

    private fun captionSpans(caption: Element): List<Span> {
        val paragraphs = caption.select("p").ifEmpty { listOf(caption) }
        return paragraphs.map { spans(it.childNodes()).trimmed() }.filter { it.isNotEmpty() }
            .reduceOrNull { all, next -> all + Span.LineBreak + next }.orEmpty()
    }

    private fun spans(nodes: List<Node>): List<Span> = nodes.flatMap { node ->
        when (node) {
            is TextNode -> listOf(Span.Text(node.text()))
            is Element -> if (node.isHidden()) emptyList() else span(node)
            else -> emptyList()
        }
    }

    private fun span(element: Element): List<Span> {
        val inner = { spans(element.childNodes()) }
        if (element.isUserName()) return listOf(Span.Text(element.userName()))
        return when (element.normalName()) {
            "br" -> listOf(Span.LineBreak)

            "strong", "b" -> listOf(Span.Bold(inner()))

            "em", "i" -> listOf(Span.Italic(inner()))

            "s", "del" -> listOf(Span.Strike(inner()))

            "u" -> listOf(Span.Underline(inner()))

            "a" -> listOf(Span.Link(element.attr("href"), inner()))

            "sup" -> if (element.hasClass("footnoteref")) {
                listOf(Span.FootnoteRef(element.text().trim().toIntOrNull() ?: 0))
            } else {
                inner()
            }

            else -> inner()
        }
    }

    private fun paragraph(spans: List<Span>): Block? {
        val trimmed = spans.trimmed()
        return if (trimmed.isEmpty()) null else Block.Paragraph(trimmed)
    }

    /** Drops the blanks and line breaks that HTML leaves around a paragraph. */
    private fun List<Span>.trimmed(): List<Span> {
        val blank = { span: Span -> span == Span.LineBreak || (span is Span.Text && span.text.isBlank()) }
        val result = dropWhile(blank).dropLastWhile(blank).toMutableList()
        (result.firstOrNull() as? Span.Text)?.let { result[0] = Span.Text(it.text.trimStart()) }
        (result.lastOrNull() as? Span.Text)?.let { result[result.lastIndex] = Span.Text(it.text.trimEnd()) }
        return result
    }

    /** An inline tag that holds a block, such as a span around a table, is a block too. */
    private fun Element.isInline(): Boolean = isUserName() || (normalName() in INLINE && children().all { it.isInline() })

    private fun Element.holdsOnlyText(besides: String? = null): Boolean =
        children().all { child -> if (child.normalName() == besides) child.holdsOnlyText() else child.isInline() }

    private companion object {
        val PAGE_INFORMATION = listOf("licensebox", "page-rate-widget-box", "rate-box-with-credit-button")
        const val ABOUT = "Author’s addendum"
        val FRAMES = listOf(
            "u-faq", "collection", "email", "email-example", "tofrom", "page", "addendum", "paper", "document", "raisa_memo",
            "report-box", "jotting", "notation", "danke", "limit", "modal", "unmargined",
        )

        val INLINE = setOf(
            "a", "abbr", "b", "big", "br", "cite", "code", "del", "em", "font", "i", "ins", "kbd", "mark", "q", "s",
            "small", "span", "strong", "sub", "sup", "tt", "u", "wbr",
        )
    }
}

/** How wide the page shows a picture, in CSS pixels: its `width`, or the width in its style. */
internal fun shownWidth(img: Element): Int? = pixels(img.attr("width")) ?: pixels(img.style("width"))

/** A width such as "300", "300px" or "300.5px"; a share of the page or any other unit says nothing. */
internal fun pixels(value: String?): Int? =
    Regex("""\s*(\d{1,5})(?:\.\d+)?\s*(?:px)?\s*""").matchEntire(value.orEmpty())?.groupValues?.get(1)?.toInt()?.takeIf { it > 0 }

/** The value of one property in an element's style, such as "300px" for width. */
internal fun Element.style(property: String): String? = attr("style")
    .split(';')
    .map { it.split(':', limit = 2) }
    .lastOrNull { it.size == 2 && it[0].trim().equals(property, ignoreCase = true) }
    ?.get(1)
    ?.trim()

/** A video of YouTube or Vimeo, from the address of the frame the page shows it in. */
internal fun video(src: String): Block.Video? {
    YouTube.find(src)?.let { return Block.Video(Block.Video.YOUTUBE, it.groupValues[1]) }
    Vimeo.find(src)?.let { return Block.Video(Block.Video.VIMEO, it.groupValues[1]) }
    return null
}

private val YouTube = Regex("""^(?:https?:)?//(?:www\.)?youtube(?:-nocookie)?\.com/embed/([A-Za-z0-9_-]{6,20})(?:[?#].*)?$""")
private val Vimeo = Regex("""^(?:https?:)?//player\.vimeo\.com/video/(\d{1,12})(?:[?#].*)?$""")

/** Marks a clipping's head while its story is read. */
private const val HEAD = "data-clipping-head"

/** A size such as "450%"; 100 for anything else. */
internal fun percent(value: String?): Int =
    Regex("""\s*(\d{1,4})(?:\.\d+)?\s*%\s*""").matchEntire(value.orEmpty())?.groupValues?.get(1)?.toInt() ?: 100

/** A part the reader can't draw, with a hint to find it in the original: its first words, or else its picture. */
internal fun withheld(element: Element): Block.Unsupported {
    val words = element.text().replace(Regex("\\s+"), " ").trim()
    val picture = element.selectFirst("img[src]")?.attr("src")?.substringAfterLast('/')?.substringBefore('?')?.ifBlank { null }
        ?: element.takeIf { it.normalName() == "img" }?.attr("src")?.substringAfterLast('/')?.ifBlank { null }
    val hint = when {
        words.length >= FEW_WORDS -> words.take(HINT).trimEnd()
        picture != null -> picture
        else -> words.ifBlank { null }
    }
    return Block.Unsupported(element.outerHtml(), hint)
}

/** A part to offer from the original, unless it shows nothing there either. */
private fun offered(element: Element): List<Block> = if (element.showsNothing()) emptyList() else listOf(withheld(element))

/** No words and only see-through pictures, such as an invisible button stretched over a link. */
internal fun Element.showsNothing(): Boolean {
    val pictures = select("img")
    return text().isBlank() && pictures.isNotEmpty() && select("iframe, video, audio, svg, canvas, object, embed").isEmpty() &&
        pictures.all { SeeThrough.matches(it.attr("src").substringAfterLast('/').substringBefore('?')) }
}

private val SeeThrough = Regex("""(?:[\w.-]*[-_])?(?:blank|transparent|spacer|clear|pixel)\.(?:png|gif)""", RegexOption.IGNORE_CASE)

/** Shorter than this, a part's words may well stand elsewhere on the page too. */
private const val FEW_WORDS = 12
private const val HINT = 60

/** A wiki account's name, with its small avatar picture in front. */
internal fun Element.isUserName() = normalName() == "span" && hasClass("printuser")

/** The name alone: the avatar is left out, and the account page isn't linked. */
internal fun Element.userName() = (select("a").lastOrNull { it.text().isNotBlank() } ?: this).text().trim()

/** The parts of the credit window that are only its frame: the buttons, the title, and how people voted. */
internal const val CREDIT_WINDOW_PARTS = ".fader, .close-credits, .modalbox > div:first-child:has(> h2), table[class^=rate_]"

/**
 * Hidden on the wiki too, by the page's own `display: none`: its theme's code, pictures for lists of pages, leftovers of
 * templates; also a hidden row, cell or point of a list. A fold's body and a tab's panel are hidden until chosen; their
 * fold and tabs read them.
 */
internal fun Element.isHidden(): Boolean = // The last word on display counts, as in a browser.
    style("display")?.substringBefore('!')?.trim().equals("none", ignoreCase = true) &&
        !hasClass("collapsible-block-unfolded") && !id().startsWith("wiki-tab-")
