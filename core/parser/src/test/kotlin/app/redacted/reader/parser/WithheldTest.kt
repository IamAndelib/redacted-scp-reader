package app.redacted.reader.parser

import app.redacted.reader.model.Block
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the reader can't draw keeps a hint, so the original can be opened at that place. The words are made up. */
class WithheldTest {
    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")

    private fun hint(html: String) = (parse(html).single() as Block.Unsupported).hint

    @Test
    fun `the hint is the start of the part's text`() {
        assertEquals(
            "The lamp hums in a dry room, and whoever enters writes down",
            hint("""<form><p>The lamp   hums in a dry room,</p><p>and whoever enters writes down the time.</p></form>"""),
        )
    }

    @Test
    fun `a part with few words is found by its picture`() {
        assertEquals("lamp-photo.jpg", hint("""<form><img src="https://scp-wiki.wdfiles.com/local--files/scp-0000/lamp-photo.jpg"/><p>Lamp</p></form>"""))
    }

    @Test
    fun `a part with few words and no picture is found by its words`() {
        assertEquals("Lamp", hint("""<form><p>Lamp</p></form>"""))
    }

    @Test
    fun `a part without words or pictures has no hint`() {
        assertEquals(null, hint("""<form></form>"""))
    }

    @Test
    fun `the wiki's rating box is no part of the page, with its button to the credits`() {
        val box = """<table class="rate_t2 bhl-true"><tr><td class="main_rate"><div class="page-rate-widget-box"><span class="number">+5</span></div></td>
            <td class="t_info" rowspan="2"><div><a class="fa fa-info" href="#u-credit-view"><img src="http://example.org/local--files/nav:side/blank.png" style="position:absolute;height:100%;width:100%" alt="blank.png" class="image"/></a></div></td></tr>
            <tr><td><span class="line_ud" style="width: 90%;"><br/></span></td></tr></table>"""
        assertEquals(listOf(Block.Paragraph(listOf(app.redacted.reader.model.Span.Text("It hums.")))), parse("$box<p>It hums.</p>"))
    }

    @Test
    fun `a part with no words and only see-through pictures is never offered`() {
        for (part in listOf(
            """<form><a href="#u-credit-view"><img src="https://example.org/blank.png"/></a></form>""",
            """<form><img src="https://example.org/files/site-transparent.png"/></form>""",
        )) {
            assertEquals(part, emptyList<Block>(), parse(part))
        }
        // A picture of something stays offered.
        assertEquals("lamp.png", hint("""<form><a href="#x"><img src="https://example.org/lamp.png"/></a></form>"""))
    }

    @Test
    fun `the hint holds no words the page hides`() {
        val html = """<form><p style="display:none">Secret words of a part the page hides from everyone</p><p>The lamp hums in a dry room, and whoever enters</p></form>"""
        assertEquals("The lamp hums in a dry room, and whoever enters", hint(html))
    }

    @Test
    fun `an offered part keeps a footnote list the page hides, as the page does everywhere`() {
        val html = """<form><p>The lamp hums in a dry room, and whoever enters</p><div style="display:none"><p>Secret.</p>
            <div class="footnotes-footer"><div class="footnote-footer" id="footnote-1"><a>1</a>. At night.</div></div></div></form>"""
        val part = parse(html).single() as Block.Unsupported
        assertTrue(part.html, "At night." in part.html && "Secret." !in part.html && "data-css" !in part.html)
    }

    @Test
    fun `an offered part keeps a footnote list that is itself hidden`() {
        val html = """<form><p>The lamp hums in a dry room, and whoever enters</p>
            <div class="footnotes-footer" style="display:none"><div class="footnote-footer" id="footnote-1"><a>1</a>. At night.</div></div></form>"""
        assertTrue((parse(html).single() as Block.Unsupported).html.contains("At night."))
    }
}
