package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pictures in the many boxes and links that pages put them in. Made-up words. */
class PictureBoxTest {
    private val files = "https://scp-wiki.wdfiles.com/local--files/scp-0000"

    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")

    private fun img(name: String = "lamp.jpg") = """<img src="$files/$name" alt="$name" class="image"/>"""

    @Test
    fun `a picture that fills the screen at a touch is that picture once`() {
        val html = """<div class="image-click-fullscreen scp-image-block block-center" style="max-width:700px;" data-feature="image-feature">
            <div class="image-click-fullscreen-base">${img()}</div><div class="image-click-fullscreen-image">${img()}</div>
            <div class="scp-image-caption show">The lamp.</div><div class="mobile-exit">✖</div></div>"""
        assertEquals(listOf(Block.Image("$files/lamp.jpg", listOf(Span.Text("The lamp.")))), parse(html))
    }

    @Test
    fun `a picture with two captions keeps both`() {
        val html = """<div class="scp-image-block"><a href="$files/lamp.jpg">${img()}</a><div class="scp-image-caption"><p>The lamp.</p></div>
            <div class="scp-image-caption"><p>[select it to enlarge]</p></div></div>"""
        val caption = listOf(Span.Text("The lamp."), Span.LineBreak, Span.Text("[select it to enlarge]"))
        assertEquals(listOf(Block.Image("$files/lamp.jpg", caption)), parse(html))
    }

    @Test
    fun `a picture linked to its own file is that picture`() {
        listOf("$files/lamp.jpg", "$files/lamp", "https://example.org/large/lamp.PNG?v=2", "", "javascript:;", "#").forEach { address ->
            assertEquals(address, listOf(Block.Image("$files/lamp.jpg")), parse("""<a href="$address" target="_blank">${img()}</a>"""))
        }
    }

    @Test
    fun `a picture that leads to another page stays offered, so its link isn't lost`() {
        listOf("/scp-0001", "https://example.org/lamp", "#note").forEach { address ->
            assertEquals(address, true, parse("""<a href="$address">${img()}</a>""").single() is Block.Unsupported)
        }
    }
}
