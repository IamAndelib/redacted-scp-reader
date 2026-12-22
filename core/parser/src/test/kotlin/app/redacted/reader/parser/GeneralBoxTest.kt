package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.parser.css.Styles
import app.redacted.reader.parser.css.readStyles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A box the reader knows nothing about shows what is in it, unless the page moves it or numbers it. Made-up words. */
class GeneralBoxTest {
    private fun parse(html: String, css: String = "") = WikidotParser(styles = Styles(listOf(readStyles(css)))).parse("""<div id="page-content">$html</div>""")

    private fun said(value: String) = Block.Paragraph(listOf(Span.Text(value)))

    @Test
    fun `a box of an unknown kind shows what is in it`() {
        val html = """<div class="odd-box"><p>Lamp.</p><div class="other"><p>Wick.</p></div>Oil.</div>"""
        assertEquals(listOf(said("Lamp."), said("Wick."), said("Oil.")), parse(html))
    }

    @Test
    fun `sections, asides, figures and the like show what is in them`() {
        listOf("section", "article", "aside", "header", "footer", "main", "nav", "figure", "figcaption", "center").forEach { tag ->
            assertEquals(tag, listOf(said("Lamp.")), parse("""<$tag class="odd"><p>Lamp.</p></$tag>"""))
        }
    }

    @Test
    fun `a span or a font that holds blocks shows them`() {
        assertEquals(listOf(said("Lamp.")), parse("""<span class="odd"><p>Lamp.</p></span>"""))
        assertEquals(listOf(said("Lamp.")), parse("""<font color="red"><p>Lamp.</p></font>"""))
    }

    @Test
    fun `a form, a drawing or a player in a box stays offered, beside the words around it`() {
        val blocks = parse("""<div class="odd"><p>Lamp.</p><form><input value="Go"><p>Wick.</p></form><svg><text>Moth</text></svg></div>""")
        assertEquals(said("Lamp."), blocks.first())
        assertEquals(listOf("form", "svg"), blocks.drop(1).map { readHtml((it as Block.Unsupported).html).body().child(0).tagName() })
    }

    @Test
    fun `a box the page moves out of reading order stays offered`() {
        listOf(
            ".odd { position: absolute }",
            ".odd { position: fixed }",
            ".odd { order: 2 }",
            ".odd { display: flex; flex-direction: column-reverse }",
            ".odd { grid-area: 1 / 2 }",
        ).forEach { css ->
            assertTrue(css, parse("""<div class="odd"><p>The lamp hums in a dry room.</p></div>""", css).single() is Block.Unsupported)
        }
        assertEquals(listOf(said("Lamp.")), parse("""<div class="odd"><p>Lamp.</p></div>""", ".odd { position: relative }"))
    }

    @Test
    fun `a box that numbers its parts with a counter stays offered`() {
        val css = ".odd p::before { content: counter(step) \". \" }"
        assertTrue(parse("""<div class="odd"><p>The lamp hums in a dry room.</p></div>""", css).single() is Block.Unsupported)
    }

    @Test
    fun `words a box writes before and after itself are read`() {
        val css = ".odd::before { content: \"Note:\" } .odd::after { content: \"End.\" }"
        assertEquals(listOf(said("Note:"), said("Lamp."), said("End.")), parse("""<div class="odd"><p>Lamp.</p></div>""", css))
    }

    @Test
    fun `a placed box with no class stays offered`() {
        assertTrue(parse("<div style=\"position: absolute\"><p>Lamp.</p></div>").single() is Block.Unsupported)
    }

    @Test
    fun `a box that numbers itself with a counter stays offered`() {
        assertTrue(parse("<div class=\"odd\"><p>Lamp.</p></div>", ".odd::before { content: counter(step) }").single() is Block.Unsupported)
    }
}
