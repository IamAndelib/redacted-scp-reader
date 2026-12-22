package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Footnote
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode

/**
 * Notes the wiki shows when a number is touched: a number (`.fnnum`) whose figure the wiki's CSS counts, and right after
 * it the note (`.fncon`), hidden until then. Read as the reader's own footnotes: the number becomes a footnote mark,
 * counted on from the page's own footnotes, and the note leaves the line for the list. Returns the notes, in page order.
 */
internal fun WikidotParser.popUpNotes(content: Element): List<Footnote> {
    val pairs = content.select(".fnnum").mapNotNull { number -> noteAfter(number)?.let { number to it } }
    if (pairs.isEmpty()) return emptyList()
    val before = content.select("sup.footnoteref").maxOfOrNull { it.text().trim().toIntOrNull() ?: 0 } ?: 0
    return pairs.mapIndexed { index, (number, note) ->
        val figure = before + index + 1
        val parts = blocks(note)
        number.replaceWith(Element("sup").addClass("footnoteref").text(figure.toString()))
        note.remove()
        footnote(figure, parts)
    }
}

/** The note right after a number, with nothing but space between; none if the page hides it for good. */
private fun noteAfter(number: Element): Element? {
    var next = number.nextSibling()
    while (next is TextNode && next.isBlank) next = next.nextSibling()
    return (next as? Element)?.takeIf { it.hasClass("fncon") && !it.isHidden() }
}

/** The page's blocks with [notes] added to its footnote list, or in a list of their own at the end. */
internal fun List<Block>.withNotes(notes: List<Footnote>): List<Block> {
    if (notes.isEmpty()) return this
    val at = indexOfFirst { it is Block.Footnotes }
    if (at < 0) return this + Block.Footnotes(notes)
    return toMutableList().apply { this[at] = Block.Footnotes((this[at] as Block.Footnotes).notes + notes) }
}
