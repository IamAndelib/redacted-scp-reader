package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Footnote
import app.redacted.reader.model.PictureCredit
import app.redacted.reader.model.Span
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Parser

/** Real pages are up to 20 levels deep. What lies deeper than this moves up, so no page can exhaust the memory. */
private const val DEEPEST = 40

internal fun readHtml(html: String): Document =
    Parser.htmlParser().apply { setMaxDepth(DEEPEST) }.parseInput(html, "")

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

    internal fun parse(content: Element): List<Block> = blocks(content)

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
            if (node is Element && !node.isInline()) {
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
                listOf(Block.Unsupported(element.outerHtml()))
            }
        "hr" -> listOf(Block.Divider)
        "blockquote" -> listOf(Block.Quote(blocks(element)))
        "ul", "ol" -> listOf(Block.ListBlock(element.normalName() == "ol", items(element)))
        "div" -> div(element)
        // Never visible on the wiki either.
        "script", "style" -> emptyList()
        "iframe" -> if (element.isStyleFrame()) emptyList() else listOf(Block.Unsupported(element.outerHtml()))
        else -> listOf(Block.Unsupported(element.outerHtml()))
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
                result += blocks(node)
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
        element.hasClass("collapsible-block") -> listOf(collapsible(element))
        element.hasClass("scp-image-block") -> listOf(image(element))
        element.hasClass("blockquote") -> listOf(Block.Quote(blocks(element)))
        element.hasClass("footnotes-footer") -> listOf(footnotes(element))
        // The class bar goes into the article's [Acs]; its words are labels the app writes itself.
        element.hasClass("anom-bar-container") && classBar(element) != null -> emptyList()
        element.hasClass("anom-bar-esoteric") && element.children().size == 1 && element.child(0).hasClass("anom-bar-container") -> div(element.child(0))
        element.classNames().isEmpty() || element.hasClass("footer-wikiwalk-nav") -> blocks(element)
        else -> listOf(Block.Unsupported(element.outerHtml()))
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
            val paragraphs = blocks(copy)
            if (paragraphs.any { it !is Block.Paragraph }) return Block.Unsupported(footer.outerHtml())
            Footnote(number, paragraphs.flatMapIndexed { at, it -> (if (at > 0) listOf(Span.LineBreak) else emptyList()) + (it as Block.Paragraph).spans })
        }
        return if (notes.isEmpty()) Block.Unsupported(footer.outerHtml()) else Block.Footnotes(notes)
    }

    private fun collapsible(element: Element): Block {
        if (element.selectFirst(".collapsible-block-content") == null) return Block.Unsupported(element.outerHtml())
        return Block.Collapsible(
            showLabel = element.selectFirst(".collapsible-block-folded .collapsible-block-link")?.text().orEmpty(),
            hideLabel = element.selectFirst(".collapsible-block-unfolded-link .collapsible-block-link")?.text().orEmpty(),
            blocks = blocks(collapsibleContent(element)),
        )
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

    private fun image(element: Element): Block {
        val caption = element.selectFirst(".scp-image-caption")
        val picture = element.select("img").singleOrNull()
        val src = picture?.attr("src").orEmpty()
        val complete = element.text() == caption?.text().orEmpty() && caption?.holdsOnlyText(besides = "p") != false
        if (src.isBlank() || !complete) return Block.Unsupported(element.outerHtml())
        val altText = picture?.attr("alt")?.let { pictures.description(it, src) }
        return Block.Image(src, caption?.let(::captionSpans).orEmpty(), pictures.find(src), altText)
    }

    private fun captionSpans(caption: Element): List<Span> {
        val paragraphs = caption.select("p").ifEmpty { listOf(caption) }
        return paragraphs.map { spans(it.childNodes()).trimmed() }.filter { it.isNotEmpty() }
            .reduceOrNull { all, next -> all + Span.LineBreak + next }.orEmpty()
    }

    private fun spans(nodes: List<Node>): List<Span> = nodes.flatMap { node ->
        when (node) {
            is TextNode -> listOf(Span.Text(node.text()))
            is Element -> span(node)
            else -> emptyList()
        }
    }

    private fun span(element: Element): List<Span> {
        val inner = { spans(element.childNodes()) }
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
    private fun Element.isInline(): Boolean = normalName() in INLINE && select("*").all { it.normalName() in INLINE }

    private fun Element.holdsOnlyText(besides: String? = null): Boolean =
        children().all { child -> if (child.normalName() == besides) child.holdsOnlyText() else child.isInline() }

    private companion object {
        val PAGE_INFORMATION = listOf("licensebox", "creditRate", "page-rate-widget-box")
        val INLINE = setOf(
            "a", "abbr", "b", "big", "br", "cite", "code", "del", "em", "font", "i", "ins", "kbd", "mark", "q", "s",
            "small", "span", "strong", "sub", "sup", "tt", "u", "wbr",
        )
    }
}

/** The wiki's hidden frame that only brings a page's look along. It holds no words. */
private fun Element.isStyleFrame(): Boolean {
    val address = attr("src").let { if (it.startsWith("//")) "https:$it" else it }
    val hidden = attr("style").replace(" ", "").contains("display:none")
    return hidden && address.substringBefore('?').let { it == "https://interwiki.scpwiki.com/styleFrame.html" || it == "http://interwiki.scpwiki.com/styleFrame.html" }
}
