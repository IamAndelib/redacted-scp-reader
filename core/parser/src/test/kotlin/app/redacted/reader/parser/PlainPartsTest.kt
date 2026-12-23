package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.parser.css.Styles
import app.redacted.reader.parser.css.readStyles
import org.junit.Assert.assertEquals
import org.junit.Test

/** Parts that need nothing from the original: they are read as the page's own text. Made-up words. */
class PlainPartsTest {
    private fun parse(html: String, css: String = "") = WikidotParser(styles = Styles(listOf(readStyles(css)))).parse(page(html))

    private fun page(html: String) = """<div id="page-content">$html</div>"""

    private fun said(value: String) = Block.Paragraph(listOf(Span.Text(value)))

    private fun bold(value: String) = Block.Paragraph(listOf(Span.Bold(listOf(Span.Text(value)))))

    @Test
    fun `a list of terms has each term in bold and what it means under it`() {
        val html = "<dl> <dt>Lamp</dt> <dd>Hums at night.</dd> <dt><strong>Wick</strong></dt> <dd><p>Dry.</p><p>Long.</p></dd> </dl>"
        assertEquals(listOf(bold("Lamp"), said("Hums at night."), bold("Wick"), said("Dry."), said("Long.")), parse(html))
    }

    @Test
    fun `a box for code that holds plain text is read as text`() {
        val html = """<div class="code"><p>Good evening.</p><blockquote><p>&gt; open lamp</p></blockquote></div>"""
        assertEquals(listOf(said("Good evening."), Block.Quote(listOf(said("> open lamp")))), parse(html))
    }

    @Test
    fun `typed lines outside the wiki's box keep every space`() {
        assertEquals(listOf(Block.Code("lamp   on\n  hum")), parse("<pre>lamp   on\n  hum</pre>"))
    }

    @Test
    fun `a tag that only gives its text a look, or that no browser knows, is what it holds`() {
        listOf("b", "u", "em", "small", "label", "lampcell").forEach { tag ->
            assertEquals(tag, listOf(said("It hums.")), parse("<$tag><p>It hums.</p></$tag>"))
        }
    }

    @Test
    fun `a button that floats over the page and leads to its top is no part of the page`() {
        val button = """<div class="up"><p><strong><a href="#page-top">TOP OF PAGE</a></strong></p></div>"""
        val css = ".up { position: fixed; bottom: 0 }"
        assertEquals(listOf(said("It hums.")), parse("<p>It hums.</p>$button", css))
        val styles = Styles(listOf(readStyles(css)))
        assertEquals(emptyList<String>(), lostWords(page("<p>It hums.</p>$button"), parse("<p>It hums.</p>$button", css), styles))
    }

    @Test
    fun `a floating box with more than the way to the top stays offered`() {
        val box = """<div class="up"><p>The lamp is watching. <a href="#page-top">Up</a></p></div>"""
        assertEquals(true, parse(box, ".up { position: fixed; bottom: 0 }").single() is Block.Unsupported)
    }
}
