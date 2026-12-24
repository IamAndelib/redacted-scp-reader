package app.redacted.reader.model

import app.redacted.reader.model.LinkTarget.File
import app.redacted.reader.model.LinkTarget.None
import app.redacted.reader.model.LinkTarget.Web
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WikiAddressTest {
    @Test
    fun `understands how people write a number`() {
        mapOf(
            "173" to "scp-173",
            " scp 49 " to "scp-049",
            "SCP-0087" to "scp-087",
            "5" to "scp-005",
            "1730-j" to "scp-1730-j",
            "scp173" to "scp-173",
            "6000" to "scp-6000",
            "001" to "scp-001",
        ).forEach { (typed, slug) -> assertEquals(typed, slug, slugFor(typed)) }
    }

    @Test
    fun `a link to a mark leads to words on the page, a bare one nowhere`() {
        assertEquals(LinkTarget.Mark("A2"), linkTarget("#A2"))
        listOf("#", "##", "").forEach { assertEquals(it, None, linkTarget(it)) }
    }

    @Test
    fun `refuses what is no number`() {
        listOf("", "  ", "plague", "12345", "-5", "173; drop", "../173").forEach { assertNull(it, slugFor(it)) }
    }

    @Test
    fun `tells files of the wiki from other pages`() {
        assertEquals(File("scp-096"), linkTarget("/scp-096"))
        assertEquals(File("scp-096"), linkTarget("/SCP-096"))
        assertEquals(File("taboo"), linkTarget("http://www.scpwiki.com/taboo#toc1"))
        assertEquals(File("scp-096"), linkTarget("https://scp-wiki.wikidot.com/scp-096"))
        assertEquals(Web("https://scp-wiki.wikidot.com/forum/t-1"), linkTarget("/forum/t-1"))
        assertEquals(Web("https://scp-wiki.wikidot.com/system:page-tags"), linkTarget("/system:page-tags"))
        assertEquals(Web("https://example.org/a"), linkTarget("https://example.org/a"))
        assertEquals(Web("https://example.org/A"), linkTarget("HTTPS://example.org/A"))
    }

    @Test
    fun `the wiki's older addresses, and links with a slip at their end, lead to its files too`() {
        for (link in listOf(
            "http://www.scp-wiki.net/scp-096",
            "https://scp-wiki.net/scp-096",
            "http://www.scp-wiki.wikidot.com/scp-096",
            "https://scp-wiki.wikidot.com/scp-096/",
            "https://scp-wiki.wikidot.com/scp-096|",
        )) {
            assertEquals(link, File("scp-096"), linkTarget(link))
        }
        // Another wiki of the archive has files of its own under the same names.
        assertEquals(Web("http://scp-int.wikidot.com/scp-096"), linkTarget("http://scp-int.wikidot.com/scp-096"))
        assertEquals(Web("https://scp-wiki.wikidot.com/a-log/offset/1"), linkTarget("/a-log/offset/1"))
    }

    @Test
    fun `ignores links that lead nowhere or could do harm`() {
        listOf(
            "", "#", "#", " # ", "javascript:;", "JavaScript:alert(1)", "file:///etc/hosts", "intent://x",
            "data:text/html,x", "ht tp://x",
        ).forEach { assertEquals(it, None, linkTarget(it)) }
    }

    @Test
    fun `knows the address of a file`() = assertEquals("https://scpwiki.com/scp-173", sourceUrl("scp-173"))

    @Test
    fun `a sound file is played, not opened`() {
        assertEquals(
            LinkTarget.Audio("https://scp-wiki.wdfiles.com/local--files/scp-0000/hum.mp3"),
            linkTarget("https://scp-wiki.wdfiles.com/local--files/scp-0000/hum.mp3"),
        )
        assertEquals(LinkTarget.Audio("https://example.org/a/Hum.OGG"), linkTarget("https://example.org/a/Hum.OGG"))
        assertEquals(LinkTarget.Web("https://example.org/mp3-player"), linkTarget("https://example.org/mp3-player"))
    }

    @Test
    fun `a sound file on plain http is fetched encrypted, as the app sends nothing in the clear`() = assertEquals(
        LinkTarget.Audio("https://scp-wiki.wdfiles.com/local--files/scp-0000/hum.mp3"),
        linkTarget("http://scp-wiki.wdfiles.com/local--files/scp-0000/hum.mp3"),
    )

    @Test
    fun `a site is named by its host, without www`() {
        assertEquals("scpwiki.com", siteOf("https://www.scpwiki.com/scp-173"))
        assertEquals("scp-wiki.wikidot.com", siteOf(" https://scp-wiki.wikidot.com/a?b=c "))
        assertEquals("example.org", siteOf("http://example.org:8080/a"))
        assertNull(siteOf("not an address"))
        assertNull(siteOf("https://exa mple.org/"))
        assertNull(siteOf(null))
    }

    @Test
    fun `knows the files of other wikis by their address`() {
        assertEquals("scp-int.wikidot.com/scp-es-090", outsideFile("http://scp-int.wikidot.com/SCP-ES-090#toc"))
        assertEquals("scpfoundation.net/scp-1390-ru", outsideFile("https://scpfoundation.net/scp-1390-ru"))
        listOf(
            "https://scp-wiki.wikidot.com/scp-096",
            "http://www.scp-wiki.net/scp-096",
            "https://www.wikidot.com/user",
            "https://example.org/scp-096",
            "https://scp-int.wikidot.com",
            "https://scp-int.wikidot.com/forum/t-1",
            "https://scp-int.wikidot.com/a?b=c",
            "ht tp://x",
        ).forEach { assertNull(it, outsideFile(it)) }
        assertEquals("SCP-ES-090", fileName("scp-es-090"))
        assertEquals("Scp a lamp", fileName("scp-a-lamp"))
    }
}
