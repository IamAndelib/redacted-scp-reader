package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import org.junit.Assert.assertEquals
import org.junit.Test

/** The wiki ends a line in its own code after every break: a browser doesn't show that as a space. */
class LineBreakTest {
    private fun spans(html: String) = (WikidotParser().parse("""<div id="page-content"><p>$html</p></div>""").single() as Block.Paragraph).spans

    @Test
    fun `a line after a break starts with its first word`() {
        val lit = Span.Bold(listOf(Span.Text("Lit:")))
        assertEquals(listOf(Span.Text("Lamp."), Span.LineBreak, lit, Span.Text(" no")), spans("Lamp.<br />\n<strong>Lit:</strong> no"))
        assertEquals(listOf(Span.Text("Lamp."), Span.LineBreak, Span.Text("Moth")), spans("Lamp.<br />\nMoth"))
    }

    @Test
    fun `a line that the author indents with fixed spaces stays indented`() {
        assertEquals(listOf(Span.Text("Lamp."), Span.LineBreak, Span.Text(" Moth")), spans("Lamp.<br />\n&nbsp;&nbsp;Moth"))
    }
}
