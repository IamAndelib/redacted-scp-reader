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
internal fun WikidotParser.popUpNotes(content: Element, notesBefore: Int = 0): List<Footnote> {
    val pairs = content.select(".fnnum").mapNotNull { number -> noteAfter(number)?.let { number to it } }
    if (pairs.isEmpty()) return emptyList()
    val before = maxOf(notesBefore, content.highestFootnote())
    return pairs.mapIndexed { index, (number, note) ->
        val figure = before + index + 1
        val parts = blocks(note)
        number.replaceWith(Element("sup").addClass("footnoteref").text(figure.toString()))
        note.remove()
        footnote(figure, parts)
    }
}

/** The highest number among the page's own footnotes, in the text or in its list (a list may have no marks in the text). */
internal fun Element.highestFootnote(): Int {
    val marked = select("sup.footnoteref").mapNotNull { it.text().trim().toIntOrNull() }
    val listed = select(".footnotes-footer").flatMap { list ->
        list.children().filter { it.hasClass("footnote-footer") }.mapIndexed { index, note -> note.footnoteNumber(index) }
    }
    return (marked + listed).maxOrNull() ?: 0
}

/** Counts the page's footnotes on from [before]: the pages of a file in parts all start at 1. */
internal fun Element.countNotesFrom(before: Int) {
    if (before == 0) return
    select("sup.footnoteref").forEach { mark -> mark.text().trim().toIntOrNull()?.let { mark.text("${it + before}") } }
    select(".footnotes-footer").forEach { list ->
        list.children().filter { it.hasClass("footnote-footer") }.forEachIndexed { index, note ->
            val number = note.footnoteNumber(index)
            note.children().firstOrNull()?.takeIf { it.normalName() == "a" && it.text().trim() == "$number" }?.text("${number + before}")
            note.id("footnote-${number + before}")
        }
    }
}

/** The note right after a number, with nothing but space between; none if the page hides either for good. */
private fun noteAfter(number: Element): Element? {
    if (number.isHidden() || number.parents().any { it.isHidden() }) return null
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
