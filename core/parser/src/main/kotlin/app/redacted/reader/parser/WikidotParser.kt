package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.PictureCredit
import app.redacted.reader.model.Span
import app.redacted.reader.model.plainText
import app.redacted.reader.model.tidied
import app.redacted.reader.parser.css.Styles
import app.redacted.reader.parser.css.UNMARKED
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Parser

/**
 * "⚠️ content warning ↑", which many pages have under their box about the file. Not `\W`: Android counts the invisible
 * character that makes ⚠ a colored picture as part of a word, Java on a PC doesn't.
 */
private val Pointer = Regex("""[^\p{L}\p{N}]*(content|spoiler) warning\s*↑[^\p{L}\p{N}]*""", RegexOption.IGNORE_CASE)

/**
 * Most pages are up to 30 levels deep, a few over 100, and the wiki's frame adds 8. What lies deeper than this moves
 * up, so no page can exhaust the memory.
 */
private const val DEEPEST = 128

/** Whether this paragraph only points up at the box with the page's warning. */
internal fun Element.pointsUp() = normalName() == "p" && Pointer.matches(text().trim())

/** Marks a clipping's head while its story is read. */
private const val HEAD = "data-clipping-head"

internal fun readHtml(html: String): Document = Parser.htmlParser().apply { setMaxDepth(DEEPEST) }.parseInput(html, "")

/**
 * Turns the HTML of a Wikidot page (its `#page-content`) into [Block]s.
 *
 * What it can't turn into a block of its own becomes [Block.Unsupported], so nothing disappears without a trace. The
 * page's [styles] decide what is hidden and what CSS writes.
 */
class WikidotParser(
    private val credits: List<PictureCredit> = emptyList(),
    private val styles: Styles = Styles.NONE,
    /** How many footnotes the parts of the file before this page have. */
    private val notesBefore: Int = 0,
) {
    internal val pictures = PictureIndex(credits)

    fun parse(html: String): List<Block> {
        val body = readHtml(html).body()
        return parse(body.selectFirst("#page-content") ?: body)
    }

    /** The blocks of another small page inside this one, with the styles it brings. */
    internal fun another(html: String): List<Block> = readHtml(html).let { WikidotParser(credits, stylesOf(it)).parse(it.body()) }

    internal fun parse(content: Element): List<Block> {
        styles.apply(content)
        placeLinkedParts(content)
        content.markLinkedWords()
        about.clear()
        warning = null
        content.countNotesFrom(notesBefore)
        val notes = popUpNotes(content, notesBefore)
        val story = findLogs(blocks(content)).withNotes(notes)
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
    internal fun blocks(parent: Element): List<Block> = blocks(parent.childNodes())

    internal fun blocks(nodes: List<Node>): List<Block> {
        val result = mutableListOf<Block>()
        val inline = mutableListOf<Node>()
        fun flush() {
            line(inline)?.let(result::add)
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
                // What a touch shows on the wiki is offered from there: it can't be touched here.
                result += if (node.isRevealed()) offered(node) else block(node)
            } else {
                inline += node
            }
        }
        flush()
        return result.stackedLists()
    }

    private fun block(element: Element): List<Block> = when (element.normalName()) {
        "p" -> if (element.pointsUp()) {
            // The page's own words only point up at the box about the file, which holds the warning.
            warning = warning ?: element.text().substringBefore('↑').trim()
            emptyList()
        } else {
            blocks(element)
        }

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

        // The summary has what the wiki's box for adults warns about. Its frame can hold more.
        "ul" if element.hasClass("modal-wrapper") && element.selectFirst(ADULT_BOX) != null ->
            blocks(element.clone().apply { select(ADULT_BOX).remove() }.children().flatMap { it.childNodes() })

        "ul", "ol" -> list(element)

        "div" -> div(element)

        "dl" -> terms(element)

        // The wiki's rating module (the rating, a vote bar, a button to the credits): page information, like the rating.
        "table" -> when {
            element.classNames().any { it.startsWith("rate_t") } -> emptyList()
            else -> classTable(element)?.let { listOf(Block.ClassBar(it)) } ?: table(element)
        }

        // Never visible on the wiki either.
        "script", "style" -> emptyList()

        "iframe" -> framed(element)

        // The wiki's form that sends a letter: pages use it for lines the author has filled in.
        "form" if element.parent()?.hasClass("mailform-box") == true -> blocks(element)

        else -> other(element)
    }

    /** A list of one item with no dot before it is only a frame, such as the box of a warning. */
    private fun list(element: Element): List<Block> {
        val items = items(element)
        val marked = element.children().filter { it.normalName() == "li" && !it.isHidden() }.let { all ->
            all.isEmpty() ||
                all.any { !it.hasAttr(UNMARKED) }
        }
        return items.singleOrNull()?.takeIf { !marked } ?: listOf(Block.ListBlock(element.normalName() == "ol", items, marked))
    }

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

    private fun div(element: Element): List<Block> = linkedPart(element) ?: when {
        // Page information, not part of the story: [WikiPage] reads it.
        PAGE_INFORMATION.any(element::hasClass) -> emptyList()

        element.id() == "u-adult-warning" -> emptyList()

        element.isLoginOfFold() -> emptyList()

        // The wiki's own list of the page's headings, with its buttons.
        element.isOwnContents() -> listOf(Block.Contents)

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
            // What else the wrapper holds stays where it is; its first link is only the box's button.
            val rest = element.clone().apply {
                select(".authorbox").remove()
                children().firstOrNull { it.normalName() == "a" }?.remove()
            }
            blocks(rest.childNodes())
        }

        // A frame the wiki draws around a fold at the top of a page: what is in it stays where it is.
        element.hasClass("info-container") -> blocks(element)

        element.hasClass("collapsible-block") -> collapsible(element)

        // Hidden on the page: it is what lists of pages show of this one.
        element.hasClass("preview") -> emptyList()

        // Frames that only give their text a look, such as an email's or a memo's.
        FRAMES.any(element::hasClass) -> blocks(element)

        element.hasClass("scp-image-block") -> pictureBox(element)

        element.hasClass("carousel-container") -> carouselBox(element)

        element.hasClass("orderwrapper") -> notice(element)?.let(::listOf) ?: generalBox(element)

        element.hasClass("pass-wrapper") -> locked(element) ?: offered(element)

        element.hasClass("blockquote") -> listOf(Block.Quote(blocks(element)))

        element.hasClass("footnotes-footer") -> listOf(footnotes(element))

        element.hasClass("code") -> code(element)

        element.hasClass("yui-navset") -> tabs(element)

        // Pages that the wiki puts in here: what they hold is part of this one.
        element.hasClass("list-pages-box") || element.hasClass("list-pages-item") -> blocks(element)

        // The class bar's words are labels the app writes itself.
        // A bar it can't read is offered whole: its labels alone would say nothing.
        element.hasClass("anom-bar-container") -> classBar(element)?.let { listOf(Block.ClassBar(it)) } ?: offered(element)

        element.hasClass("scale") -> olderHeader(element)?.let { listOf(Block.ClassBar(it)) } ?: offered(element)

        element.hasClass("colmod-block") -> listFold(element)

        element.hasClass("earthworm") -> leadingOn(element)

        element.hasClass("anom-bar-esoteric") && element.children().size == 1 && element.child(0).hasClass("anom-bar-container") ->
            div(element.child(0))

        element.classNames().isEmpty() && clipping(element) != null -> listOf(clipping(element)!!)

        else -> generalBox(element)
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
            body = blocks(rest).tidied(),
        )
    }

    /** Whether every child is one of [tags], with no words of its own beside them. */
    private fun Element.holdsOnly(vararg tags: String): Boolean = children().all { it.tagName() in tags } && textNodes().all { it.isBlank }

    internal fun spans(nodes: List<Node>): List<Span> = nodes.flatMap { node ->
        when (node) {
            is TextNode -> node.wordsInLine()
            is Element -> if (node.isHidden() || node.isUnderOfBefore()) emptyList() else swapOrSpan(node)
            else -> emptyList()
        }
    }

    private fun swapOrSpan(element: Element): List<Span> {
        val beside = element.swapBeside() ?: return span(element)
        return listOf(swap(span(element).trimmed(), span(beside.under).trimmed()))
    }

    private fun span(element: Element): List<Span> {
        val inner = {
            val swap = element.swapInside()
            if (swap ==
                null
            ) {
                spans(element.childNodes())
            } else {
                listOf(swap(spans(swap.shown).trimmed(), span(swap.under).trimmed()))
            }
        }
        return when (element.normalName()) {
            "span" if element.hasAttr(LINKED_WORDS) -> element.withMarks(inner())

            "span" if element.isUserName() -> listOf(Span.Text(element.userName()))

            "input", "select", "textarea" -> listOf(Span.Text(element.written()))

            "br" -> listOf(Span.LineBreak)

            "strong", "b" -> listOf(Span.Bold(inner()))

            "em", "i" -> listOf(Span.Italic(inner()))

            "s", "del" -> listOf(Span.Strike(inner()))

            "u" -> listOf(Span.Underline(inner()))

            "a" -> listOf(Span.Link(if (element.hasAttr(NOWHERE)) "#" else element.attr("href"), inner()))

            "sup" -> if (element.hasClass("footnoteref")) {
                listOf(Span.FootnoteRef(element.text().trim().toIntOrNull() ?: 0))
            } else {
                inner()
            }

            else -> inner()
        }
    }

    /** A run of inline nodes as a paragraph; a line with words only a touch on the wiki shows is offered from there whole. */
    private fun line(nodes: List<Node>): Block? = if (nodes.any { it is Element && it.hidesWords() }) {
        withheld(Element("p").appendChildren(nodes.map(Node::clone)))
    } else {
        paragraph(spans(nodes))
    }

    private fun paragraph(spans: List<Span>): Block? {
        val trimmed = spans.trimmed()
        return if (trimmed.isEmpty()) null else Block.Paragraph(trimmed)
    }

    /** Drops the blanks and line breaks that HTML leaves around a paragraph. */
    internal fun List<Span>.trimmed(): List<Span> {
        val blank = { span: Span -> span == Span.LineBreak || (span is Span.Text && span.text.isBlank()) }
        val result = dropWhile(blank).dropLastWhile(blank).toMutableList()
        (result.firstOrNull() as? Span.Text)?.let { result[0] = it.copy(text = it.text.trimStart()) }
        (result.lastOrNull() as? Span.Text)?.let { result[result.lastIndex] = it.copy(text = it.text.trimEnd()) }
        return result
    }

    /** An inline tag that holds a block, such as a span around a table, is a block too. */
    private fun Element.isInline(): Boolean = isUserName() || isFormField() || (normalName() in INLINE && children().all { it.isInline() })

    internal fun Element.holdsOnlyText(besides: String? = null): Boolean =
        children().all { child -> if (child.normalName() == besides) child.holdsOnlyText() else child.isInline() }

    private companion object {
        val PAGE_INFORMATION = listOf("licensebox", "page-rate-widget-box", "rate-box-with-credit-button")
        const val ABOUT = "Author’s addendum"
        val FRAMES = listOf(
            "u-faq", "collection", "email", "email-example", "tofrom", "page", "addendum", "paper", "document", "raisa_memo",
            "report-box", "jotting", "notation", "danke", "limit", "modal", "unmargined",
        )
    }
}

/** Tags that stay in the line of text around them, unless they hold a block. */
internal val INLINE = setOf(
    "a", "abbr", "b", "big", "br", "cite", "code", "del", "em", "font", "i", "ins", "kbd", "mark", "q", "s", "small", "span",
    "strong", "sub", "sup", "tt", "u", "wbr",
)

/** The node's words. The wiki ends a line in its own code after every break, which isn't a space to read; a fixed space is the author's. */
private fun TextNode.wordsInLine(): List<Span> {
    // Marked words have a part of their own around them.
    val before = previousSibling() ?: (parent() as? Element)?.let { if (it.hasAttr(LINKED_WORDS)) it.previousSibling() else null }
    val afterBreak = (before as? Element)?.normalName() == "br"
    val indented = wholeText.trimStart(' ', '\n', '\r', '\t').startsWith('\u00A0')
    val words = if (afterBreak && !indented) text().trimStart() else text()
    return if (words.isEmpty()) emptyList() else listOf(Span.Text(words))
}
