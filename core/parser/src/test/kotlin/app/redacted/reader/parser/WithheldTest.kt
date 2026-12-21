package app.redacted.reader.parser

import app.redacted.reader.model.Block
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the reader can't draw keeps a hint, so the original can be opened at that place. The words are made up. */
class WithheldTest {
    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")

    private fun hint(html: String) = (parse(html).single() as Block.Unsupported).hint

    @Test
    fun `the hint is the start of the part's text`() {
        assertEquals(
            "The lamp hums in a dry room, and whoever enters writes down",
            hint("""<div class="odd-box"><p>The lamp   hums in a dry room,</p><p>and whoever enters writes down the time.</p></div>"""),
        )
    }

    @Test
    fun `a part with few words is found by its picture`() {
        assertEquals("lamp-photo.jpg", hint("""<div class="odd-box"><img src="https://scp-wiki.wdfiles.com/local--files/scp-0000/lamp-photo.jpg"/><p>Lamp</p></div>"""))
    }

    @Test
    fun `a part with few words and no picture is found by its words`() {
        assertEquals("Lamp", hint("""<div class="odd-box"><p>Lamp</p></div>"""))
    }

    @Test
    fun `a part without words or pictures has no hint`() {
        assertEquals(null, hint("""<div class="odd-box"></div>"""))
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
            """<div class="odd-box"><a href="#u-credit-view"><img src="https://example.org/blank.png"/></a></div>""",
            """<div class="odd-box"><img src="https://example.org/files/site-transparent.png"/></div>""",
        )) {
            assertEquals(part, emptyList<Block>(), parse(part))
        }
        // A picture of something stays offered.
        assertEquals("lamp.png", hint("""<div class="odd-box"><a href="#x"><img src="https://example.org/lamp.png"/></a></div>"""))
    }
}
