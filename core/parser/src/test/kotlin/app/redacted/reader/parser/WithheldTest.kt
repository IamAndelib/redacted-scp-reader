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
}
