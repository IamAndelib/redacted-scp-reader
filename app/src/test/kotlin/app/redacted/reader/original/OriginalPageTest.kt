package app.redacted.reader.original

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OriginalPageTest {
    @Test
    fun `the wiki's own servers`() {
        listOf("scpwiki.com", "www.scpwiki.com", "SCP-WIKI.wikidot.com", "scp-wiki.wdfiles.com", "cdn.scpwiki.com", "interwiki.scpwiki.com",
            // Wikidot's own scripts: without them the wiki's page never finishes loading.
            "d3g0gp89917ko0.cloudfront.net").forEach {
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
        val script = findPartScript("He said \"stop\" </script><b>\\", "WITHHELD PART", "#F2C14E")
        assertTrue(script, script.contains("""He said \"stop\" \u003c/script\u003e\u003cb\u003e\\"""))
        assertFalse(script, script.contains("</script>"))
        assertTrue(script.contains("\"WITHHELD PART\""))
        assertTrue(script.contains("\"#F2C14E\""))
    }

    @Test
    fun `line breaks in a hint don't end the script's string`() {
        assertEquals(false, findPartScript("a\nb\u2028c", "L", "#000000").contains("\n" + "b"))
    }
}
