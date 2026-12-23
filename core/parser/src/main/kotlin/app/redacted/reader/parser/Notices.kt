package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node

/** The parts of an order besides its title. The wiki moves them over its seal; here they follow each other. */
private val STACKED = listOf("orderdescription", "itemno")

/** An order or a warning drawn over a seal; null when it has no title, or one that isn't only words. */
internal fun WikidotParser.notice(box: Element): Block? {
    val top: Element = box.children().firstOrNull { it.hasClass("ordertitle") } ?: return null
    val title = blocks(top).map { it.line() }.reduceOrNull { all, next ->
        if (all == null ||
            next == null
        ) {
            null
        } else {
            all + Span.LineBreak + next
        }
    }
    val lines = blocks((box.childNodes() - top).flatMap { if (it is Element && STACKED.any(it::hasClass)) parted(it) else listOf(it) })
    // A large line under the title is still a line of the order, not the name of a section.
    return title?.let {
        Block.Notice(it, lines.map { line -> if (line is Block.Heading) Block.Paragraph(listOf(Span.Bold(line.spans))) else line })
    }
}

/** What a part holds, between two breaks of its own: its words don't run into those beside it. */
private fun parted(part: Element): List<Node> = listOf(Element("div").appendChildren(part.childNodes().map(Node::clone)))

private fun Block.line(): List<Span>? = when (this) {
    is Block.Heading -> spans
    is Block.Paragraph -> spans
    else -> null
}
