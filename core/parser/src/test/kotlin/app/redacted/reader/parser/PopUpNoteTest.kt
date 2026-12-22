package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Footnote
import app.redacted.reader.model.Span
import app.redacted.reader.parser.css.Styles
import app.redacted.reader.parser.css.readStyles
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A note the wiki shows when its number is touched: a number (`fnnum`) the wiki's CSS counts, and right after it the note
 * (`fncon`). Read as the reader's own footnotes. Made-up words.
 */
class PopUpNoteTest {
    private fun parse(html: String, css: String = "") = WikidotParser(styles = Styles(listOf(readStyles(css)))).parse("""<div id="page-content">$html</div>""")

    private fun text(value: String) = Span.Text(value)

    private fun pair(note: String) = """<span class="fnnum">.</span><span class="fncon">$note</span>"""

    @Test
    fun `a note shown on a touch becomes a footnote, and its number stays in the line`() {
        assertEquals(
            listOf(
                Block.Paragraph(listOf(text("The lamp hums"), Span.FootnoteRef(1), text(" at night."))),
                Block.Footnotes(listOf(Footnote(1, listOf(text("Only in winter."))))),
            ),
            parse("<p>The lamp hums${pair("Only in winter.")} at night.</p>"),
        )
    }

    @Test
    fun `notes are numbered in the order of the page, as the wiki counts them`() {
        val blocks = parse("<p>Lamp${pair("First.")}.</p><p>Wick${pair("Second.")}.</p>")
        assertEquals(listOf(1, 2), blocks.filterIsInstance<Block.Paragraph>().flatMap { it.spans.filterIsInstance<Span.FootnoteRef>() }.map { it.number })
        assertEquals(listOf("First.", "Second."), (blocks.last() as Block.Footnotes).notes.map { (it.spans.single() as Span.Text).text })
    }

    @Test
    fun `beside the page's own footnotes, they follow its numbers in the same list`() {
        val html = """<p>Lamp<sup class="footnoteref"><a href="javascript:;">1</a></sup> and wick${pair("Second.")}.</p>
            <div class="footnotes-footer"><div class="footnote-footer" id="footnote-1"><a href="javascript:;">1</a>. First.</div></div>"""
        val blocks = parse(html)
        val line = blocks.first() as Block.Paragraph
        assertEquals(listOf(1, 2), line.spans.filterIsInstance<Span.FootnoteRef>().map { it.number })
        assertEquals(listOf(Block.Footnotes(listOf(Footnote(1, listOf(text("First."))), Footnote(2, listOf(text("Second.")))))), blocks.drop(1))
    }

    @Test
    fun `a page that brings the note's CSS itself still reads it as a footnote, not as a line to offer`() {
        val css = ".fnnum { color: transparent } .fncon { visibility: hidden; opacity: 0 } .fnnum:hover + .fncon { visibility: visible; opacity: 1 }"
        assertEquals(
            listOf(
                Block.Paragraph(listOf(text("The lamp hums"), Span.FootnoteRef(1), text("."))),
                Block.Footnotes(listOf(Footnote(1, listOf(text("Only in winter."))))),
            ),
            parse("<p>The lamp hums${pair("Only in winter.")}.</p>", css),
        )
    }

    @Test
    fun `a number with no note right after it is left as it is`() {
        assertEquals(listOf(Block.Paragraph(listOf(text("Lamp"), text("."), text(" Wick.")))), parse("""<p>Lamp<span class="fnnum">.</span> Wick.</p>"""))
    }

    @Test
    fun `they count on after the page's own footnotes even when the text has no marks for those`() {
        val html = """<p>Lamp${pair("Third.")}.</p><div class="footnotes-footer">
            <div class="footnote-footer" id="footnote-1"><a href="javascript:;">1</a>. One.</div>
            <div class="footnote-footer" id="footnote-2"><a href="javascript:;">2</a>. Two.</div></div>"""
        val blocks = parse(html)
        assertEquals(listOf(3), (blocks.first() as Block.Paragraph).spans.filterIsInstance<Span.FootnoteRef>().map { it.number })
        assertEquals(listOf(1, 2, 3), (blocks.last() as Block.Footnotes).notes.map { it.number })
    }

    @Test
    fun `a note in a part the page hides is left out with it`() {
        assertEquals(listOf(Block.Paragraph(listOf(text("Lamp.")))), parse("""<p>Lamp.</p><div class="box"><p>Wick${pair("Hidden.")}.</p></div>""", ".box { display: none }"))
    }
}
