package app.redacted.reader.original

import app.redacted.reader.designsystem.HazardBlack
import app.redacted.reader.designsystem.Scrim
import app.redacted.reader.designsystem.css
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OriginalPageTest {
    @Test
    fun `the wiki's own servers`() {
        listOf(
            "scpwiki.com",
            "www.scpwiki.com",
            "SCP-WIKI.wikidot.com",
            "scp-wiki.wdfiles.com",
            "cdn.scpwiki.com",
            "interwiki.scpwiki.com",
            // Wikidot's own scripts: without them the wiki's page never finishes loading.
            "d3g0gp89917ko0.cloudfront.net",
        ).forEach {
            assertTrue(it, isWikiServer(it))
        }
    }

    @Test
    fun `anyone else`() {
        listOf("ads.example.com", "scpwiki.com.example.org", "notscpwiki.com", "wikidot.co", "fonts.googleapis.com", "other.cloudfront.net", "cloudfront.net", "", null).forEach {
            assertFalse(it.toString(), isWikiServer(it))
        }
    }

    @Test
    fun `the finder carries the hint as text, whatever it holds`() {
        val script = partScript("He said \"stop\" </script><b>\\", "WITHHELD PART", "#F2C14E", alone = false, ground = "#0E1116")
        assertTrue(script, script.contains("""He said \"stop\" \u003c/script\u003e\u003cb\u003e\\"""))
        assertFalse(script, script.contains("</script>"))
        assertTrue(script.contains("\"WITHHELD PART\""))
        assertTrue(script.contains("\"#F2C14E\""))
    }

    @Test
    fun `line breaks in a hint don't end the script's string`() {
        assertEquals(false, partScript("a\nb\u2028c", "L", "#000000", alone = false, ground = "#000000").contains("\n" + "b"))
    }

    @Test
    fun `Fragment asks for the part alone on the room's ground, Source for the whole page`() {
        assertEquals("\"Test B-2\", \"WITHHELD PART\", \"#F2C14E\", true, \"#0E1116\"", partArguments("Test B-2", "WITHHELD PART", "#F2C14E", alone = true, ground = "#0E1116"))
        assertEquals("\"Test B-2\", \"WITHHELD PART\", \"#F2C14E\", false, \"#0E1116\"", partArguments("Test B-2", "WITHHELD PART", "#F2C14E", alone = false, ground = "#0E1116"))
        val script = partScript("Test B-2", "WITHHELD PART", "#F2C14E", alone = true, ground = "#0E1116")
        assertTrue(script.trimEnd().endsWith("(" + partArguments("Test B-2", "WITHHELD PART", "#F2C14E", alone = true, ground = "#0E1116") + ");"))
    }

    @Test
    fun `what isn't the part goes before the page's own styles, which may insist on showing it`() {
        val script = partScript("x", "L", "#000000", alone = true, ground = "#000000")
        assertTrue("setProperty('display', how, 'important')" in script)
        assertFalse(".style.display" in script)
    }

    @Test
    fun `the label stands above a row of things, not in it`() {
        val script = partScript("x", "L", "#000000", alone = false, ground = "#000000")
        assertTrue(script.indexOf("/flex|grid/") in 1..<script.indexOf("spot.parentNode.insertBefore(tag, spot)"))
    }

    @Test
    fun `a part alone stands in the middle, and one taller than the screen begins at the top`() {
        val script = partScript("x", "L", "#000000", alone = true, ground = "#000000")
        assertTrue(script.contains("min-height:100vh") && script.contains("'margin', 'auto 0', 'important'"))
    }

    @Test
    fun `each time, what the last time did is undone first, so switching needs no new page`() {
        val script = partScript("x", "L", "#000000", alone = true, ground = "#000000")
        val undo = script.indexOf("data-rd-kept")
        assertTrue(undo in 0 until script.indexOf("querySelectorAll('*')"))
        assertTrue(script.contains("removeAttribute('data-rd-kept')"))
    }

    @Test
    fun `the wiki's folds around the part are opened, and the part is brought into view`() {
        val script = partScript("x", "L", "#000000", alone = false, ground = "#000000")
        assertTrue(script.contains("collapsible-block-unfolded"))
        assertTrue(script.contains("scrollIntoView"))
    }

    @Test
    fun `a link to another file opens it in the reader, anything else stays here`() {
        val start = "https://scpwiki.com/scp-6019"
        assertEquals("scp-173", fileToOpen("https://scp-wiki.wikidot.com/scp-173", start))
        assertEquals("scp-173", fileToOpen("https://scpwiki.com/scp-173", start))
        assertEquals(null, fileToOpen("https://scpwiki.com/scp-6019", start))
        assertEquals(null, fileToOpen("https://scpwiki.com/scp-6019#part-2", start))
        assertEquals(null, fileToOpen("https://example.org/scp-173", start))
        assertEquals(null, fileToOpen("https://scpwiki.com/system:page-tags/tag/keter", start))
    }

    @Test
    fun `the page's own look takes the app's colors as CSS writes them, without their strength`() {
        assertEquals("#17191C", HazardBlack.css())
        assertEquals("#000000", Scrim.css())
        val script = partScript("x", "L", "#000000", alone = true, ground = "#000000")
        assertTrue(script.contains("background:#FFFFFF;color:#17191C"))
    }
}
