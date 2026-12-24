package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Passcode
import app.redacted.reader.model.Span
import app.redacted.reader.model.asksLogin
import app.redacted.reader.parser.css.Styles
import app.redacted.reader.parser.css.readStyles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A part of a page behind a passcode: the lock is a small page of its own that knows the code. */
class PasscodeTest {
    private val frame = "/scp-0000/html/0a1b2c3d-123"
    private val css = ".pass-content { display: none } .pass-check[style^=\"height: 1600\"] + .pass-content { display: block }"
    private val page = """<div id="page-content"><p>It hums.</p><div class="pass-wrapper"><iframe src="$frame" class="pass-check html-block-iframe"></iframe>
        <div class="pass-content"><p>The lamp is a moth.</p></div></div></div>"""

    private fun lock(code: String) = """<html><body><script>function verify() { if(document.getElementById('pw-field').value == $code){ open(); } }</script>
        <form id="logic" onsubmit="verify(); return false"><input type="text" id="pw-field"><input type="submit" value="SUBMIT"></form></body></html>"""

    private fun locked(html: String) = WikidotParser(styles = Styles(listOf(readStyles(css)))).parse(html).last() as Block.Collapsible

    @Test
    fun `the words behind a lock are a part of the file that asks for its code`() {
        val part = locked(withFound(page, mapOf(frame to foundIn(lock("\"Lit & lamp\"")))))
        assertEquals(Passcode("Lit & lamp"), part.passcode)
        assertEquals(listOf(Block.Paragraph(listOf(Span.Text("The lamp is a moth.")))), part.blocks)
        assertTrue(part.asksLogin)
        assertEquals(Passcode("moth"), locked(withFound(page, mapOf(frame to foundIn(lock("'moth'"))))).passcode)
    }

    @Test
    fun `without its lock's page the part is there all the same, its code unknown`() {
        assertEquals(Passcode(null), locked(page).passcode)
        assertEquals(1, locked(page).blocks.size)
    }

    @Test
    fun `capitals and spaces around the code don't matter, other words do`() {
        assertTrue(Passcode("Lit lamp").opens(" lit Lamp "))
        assertFalse(Passcode("Lit lamp").opens("litlamp"))
        assertFalse(Passcode(null).opens(""))
    }

    @Test
    fun `a lock with nothing behind it on the page is offered from the original`() {
        val alone = """<div id="page-content"><iframe src="$frame" class="pass-check html-block-iframe"></iframe></div>"""
        val blocks = WikidotParser().parse(withFound(alone, mapOf(frame to foundIn(lock("\"moth\"")))))
        assertTrue("$blocks", blocks.single() is Block.Unsupported)
    }

    @Test
    fun `words beside the lock are kept`() {
        val hinted = page.replace("<div class=\"pass-wrapper\">", "<div class=\"pass-wrapper\">Hint: wings.")
        val blocks = WikidotParser(styles = Styles(listOf(readStyles(css)))).parse(hinted)
        assertTrue("$blocks", "Hint: wings." in blocks.toString() && "The lamp is a moth." in blocks.toString())
    }

    @Test
    fun `whatever else stands in the lock's box keeps its place, and the part still opens`() {
        val more = page.replace("<div class=\"pass-wrapper\">", "<div class=\"pass-wrapper\"><p>Hint: wings.</p>")
            .replace("</div></div></div>", "</div><p> </p><p>It closes.</p></div></div>")
        val blocks = WikidotParser(styles = Styles(listOf(readStyles(css)))).parse(more)
        assertEquals(listOf("Paragraph", "Paragraph", "Collapsible", "Paragraph"), blocks.map { it::class.simpleName })
        assertTrue("The lamp is a moth." in blocks[2].toString() && "It closes." in blocks[3].toString())
    }

    @Test
    fun `a lock built another way is offered from the original, not left out`() {
        val other = page.replace(Regex("<iframe.*</iframe>"), "")
        val last = WikidotParser(styles = Styles(listOf(readStyles(css)))).parse(other).last()
        assertTrue(last.toString(), last is Block.Unsupported)
    }
}
