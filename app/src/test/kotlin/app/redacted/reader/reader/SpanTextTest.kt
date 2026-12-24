package app.redacted.reader.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpanTextTest {
    private val opened = mutableListOf<LinkTarget>()

    private val bar = SpanStyle(Color.Red)

    private fun draw(vararg spans: Span) = spans.toList().toAnnotatedString(redaction = bar, onLink = opened::add)

    private fun AnnotatedString.bars() = spanStyles.filter { it.item == bar }.map { text.substring(it.start, it.end) }

    private fun AnnotatedString.links() = getLinkAnnotations(0, length)

    @Test
    fun `bold inside italic keeps both`() {
        val text = draw(Span.Italic(listOf(Span.Text("a "), Span.Bold(listOf(Span.Text("b"))))))
        assertEquals("a b", text.text)
        val onB = text.spanStyles.filter { it.start <= 2 && it.end > 2 }.map { it.item }
        assertTrue(onB.any { it.fontWeight == FontWeight.Bold })
        assertTrue(onB.any { it.fontStyle == FontStyle.Italic })
    }

    @Test
    fun `draws line breaks and footnote numbers`() {
        val text = draw(Span.Text("One"), Span.FootnoteRef(2), Span.LineBreak, Span.Text("Two"))
        assertEquals("One2\nTwo", text.text)
        val raised = text.spanStyles.single { it.item.baselineShift == BaselineShift.Superscript }
        assertEquals("2", text.text.substring(raised.start, raised.end))
    }

    @Test
    fun `tapping a link says where it leads`() {
        val text = draw(
            Span.Link("/scp-096", listOf(Span.Text("file"))),
            Span.Link("https://example.org/a", listOf(Span.Text("web"))),
        )
        text.links().map { it.item as LinkAnnotation.Clickable }.forEach { it.linkInteractionListener!!.onClick(it) }
        assertEquals(listOf(LinkTarget.File("scp-096"), LinkTarget.Web("https://example.org/a")), opened)
    }

    @Test
    fun `a link to words that aren't on the page is plain text`() {
        val words = listOf(Span.Link("#here", listOf(Span.Text("this"))), Span.Link("#gone", listOf(Span.Text("that"))))
        val text = words.toAnnotatedString(leads = { it == "here" }) { opened += it }
        assertEquals("thisthat", text.text)
        text.links().map { it.item as LinkAnnotation.Clickable }.forEach { it.linkInteractionListener!!.onClick(it) }
        assertEquals(listOf(LinkTarget.Mark("here")), opened)
    }

    @Test
    fun `a run of blocks becomes one bar`() {
        val text = draw(Span.Text("Dr. █████ and █ left"))
        assertEquals("Dr. █████ and █ left", text.text)
        assertEquals(listOf("█████", "█"), text.bars())
        assertEquals("Dr. redacted and redacted left", spoken(text.text))
    }

    @Test
    fun `a bar inside a link and inside bold`() {
        val text = draw(Span.Link("/scp-096", listOf(Span.Text("a ██"))), Span.Bold(listOf(Span.Text("███ b"))))
        assertEquals(listOf("██", "███"), text.bars())
        assertEquals(1, text.links().size)
    }

    @Test
    fun `REDACTED in brackets stays text`() {
        val text = draw(Span.Text("[REDACTED] and [DATA EXPUNGED]"))
        assertEquals(emptyList<String>(), text.bars())
        assertEquals("[REDACTED] and [DATA EXPUNGED]", spoken(text.text))
    }

    @Test
    fun `a link that leads nowhere is plain text`() {
        val text = draw(Span.Link("javascript:;", listOf(Span.Text("x"))))
        assertEquals("x", text.text)
        assertEquals(0, text.links().size)
    }

    @Test
    fun `a footnote number lights up when pressed, as a link does, one press look`() {
        val text = listOf(Span.Text("Seen"), Span.FootnoteRef(1), Span.Link("/scp-096", listOf(Span.Text("file"))))
            .toAnnotatedString(SpanStyle(Color.Blue), onFootnote = { _, _ -> }, touch = LinkTouch(SpanStyle(Color.Cyan), null) {}, onLink = {})
        val pressed = text.links().map { (it.item as LinkAnnotation.Clickable).styles?.pressedStyle?.color }
        assertEquals(2, pressed.size)
        assertTrue("$pressed", pressed.all { it == Color.Cyan })
        assertEquals(pressed[0], pressed[1])
    }
}
