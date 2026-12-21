package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The structures are the wiki's own and its authors' frames; the words are made up. */
class FramesTest {
    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")

    @Test
    fun `a page's preview is hidden on the page, as on the wiki`() {
        assertEquals(listOf(Block.Paragraph(listOf(Span.Text("It hums.")))), parse("""<div class="preview"><p>A lamp that listens.</p></div><p>It hums.</p>"""))
    }

    @Test
    fun `frames that only give text a look are read as the text`() {
        val frames = listOf("email", "email-example", "page", "addendum", "paper", "document", "raisa_memo", "report-box", "jotting", "notation", "danke", "limit", "modal", "collection", "u-faq", "tofrom")
        frames.forEach { frame ->
            assertEquals(frame, listOf(Block.Paragraph(listOf(Span.Text("It hums.")))), parse("""<div class="$frame"><p>It hums.</p></div>"""))
        }
        val email = parse("""<div class="email"><div class="tofrom"><p><strong>TO:</strong> Ann Vale<br/><strong>FROM:</strong> Bo Reed</p></div><hr/><p>It hums.</p></div>""")
        assertEquals(3, email.size)
        assertTrue(email.none { it.hasUnsupported() })
    }

    @Test
    fun `a fold without its content box is still a fold`() {
        val fold = parse(
            """<div class="collapsible-block"><div class="collapsible-block-folded"><a class="collapsible-block-link" href="javascript:;">+ Log</a></div>
               <div class="collapsible-block-unfolded" style="display:none"><div class="collapsible-block-unfolded-link"><a class="collapsible-block-link" href="javascript:;">- Log</a></div>
               <p>It hums.</p><h3><span>Later</span></h3></div></div>""",
        ).single()
        assertEquals(Block.Collapsible("+ Log", "- Log", listOf(Block.Paragraph(listOf(Span.Text("It hums."))), Block.Heading(3, listOf(Span.Text("Later"))))), fold)
    }

    @Test
    fun `a list-style fold is a fold`() {
        val fold = parse(
            """<div class="colmod-block"><ul><li class="folded"><ul><li style="list-style: none"> </li></ul>
               <div class="colmod-link-top"><div class="foldable-list-container"><a href="javascript:;">Open the log</a><a href="javascript:;">Close the log</a></div></div>
               <div class="colmod-content"><p>It hums.</p></div></li></ul></div>""",
        ).single()
        assertEquals(Block.Collapsible("Open the log", "Close the log", listOf(Block.Paragraph(listOf(Span.Text("It hums."))))), fold)
    }

    @Test
    fun `a picture outside the wiki's picture box is a picture`() {
        val picture = parse("""<img alt="lamp.jpg" class="image" src="https://scp-wiki.wdfiles.com/local--files/scp-0000/lamp.jpg"/>""").single()
        assertTrue(picture is Block.Image)
        assertEquals("https://scp-wiki.wdfiles.com/local--files/scp-0000/lamp.jpg", (picture as Block.Image).src)
    }

    @Test
    fun `no words are lost`() {
        val html = """<div id="page-content"><div class="preview"><p>A lamp that listens.</p></div><div class="email"><p>It hums.</p></div>
            <img alt="lamp.jpg" class="image" src="https://scp-wiki.wdfiles.com/local--files/scp-0000/lamp.jpg"/></div>"""
        assertEquals(emptyList<String>(), lostWords(html, WikidotParser().parse(html)))
    }

    @Test
    fun `a list fold's closing link at its end is the fold's own close, no lost words`() {
        val html = """<div id="page-content"><div class="colmod-block"><ul><li class="folded"><ul><li style="list-style: none"> </li></ul>
               <div class="colmod-link-top"><div class="foldable-list-container"><a href="javascript:;">+ Lamp log</a><a href="javascript:;">- Lamp log</a></div></div>
               <div class="colmod-content"><p>It hums.</p></div>
               <div class="colmod-link-end"><div class="foldable-list-container"><a href="javascript:;">^ Lamp log</a></div></div></li></ul></div></div>"""
        assertEquals(emptyList<String>(), lostWords(html, WikidotParser().parse(html)))
    }
}
