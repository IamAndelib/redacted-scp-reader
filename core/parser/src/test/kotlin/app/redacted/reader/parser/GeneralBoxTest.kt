package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.parser.css.Styles
import app.redacted.reader.parser.css.readStyles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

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
        ).forEach { css ->
            assertTrue(css, parse("""<div class="odd"><p>The lamp hums in a dry room.</p></div>""", css).single() is Block.Unsupported)
        }
        assertEquals(listOf(said("Lamp.")), parse("""<div class="odd"><p>Lamp.</p></div>""", ".odd { position: relative }"))
    }

    private fun grid(first: String, second: String, third: String = "") = parse(
        """<div style="display: grid"><div style="$first"><p>Lamp.</p></div><div style="$second"><p>Shed.</p></div><div style="$third"><p>Door.</p></div></div>""",
    )

    @Test
    fun `a grid laid out in the order it is written is read as it stands`() {
        val read = listOf(said("Lamp."), said("Shed."), said("Door."))
        listOf(
            grid("grid-row-start: 1", "grid-row-start: 2; grid-column-start: span 2", "grid-row-start: 2; grid-column-start: span 2"),
            grid("grid-area: 1 / 1", "grid-area: 1 / 2 / 3 / 4", "grid-row: 2 / span 2; grid-column: 1"),
            grid("grid-column: 1 / span 2", "", "grid-column: 1 / -1"),
        ).forEach { assertEquals(read, it) }
    }

    @Test
    fun `a grid that puts a part before one written earlier stays offered there`() {
        listOf(
            grid("grid-row: 2", "grid-row: 1", "grid-row: 3"),
            grid("grid-area: 1 / 2", "grid-area: 1 / 1", "grid-area: 2 / 1"),
            grid("grid-area: 1 / 1", "grid-area: 1 / 1", "grid-area: 2 / 1"),
            grid("", "grid-row: 1", ""),
            grid("", "grid-area: lamp", ""),
            grid("", "grid-row: -1", ""),
            grid("", "grid-row-end: 2", ""),
        ).forEach { assertTrue(it.toString(), it[1] is Block.Unsupported) }
    }

    @Test
    fun `a grid of 20,000 parts is read quickly`() {
        val parts = (1..10_000).joinToString("") { """<div></div><div style="grid-row: ${it + 1}"><p>Lamp.</p></div>""" }
        val time = measureTime { assertEquals(10_000, parse("""<div style="display: grid">$parts</div>""").size) }
        assertTrue("$time", time < 3.seconds)
    }

    @Test
    fun `a placed box with nothing in it is only decoration`() {
        assertEquals(listOf(said("Lamp.")), parse("""<div style="position: absolute; opacity: 0.2"> </div><p>Lamp.</p>"""))
        assertTrue(parse("""<div style="position: absolute"><canvas></canvas></div>""").single() is Block.Unsupported)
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
