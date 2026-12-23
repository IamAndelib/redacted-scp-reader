package app.redacted.reader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class KeptPagesTest {
    @get:Rule
    val temporary = TemporaryFolder()
    private val folder get() = File(temporary.root, "pages")
    private val pages by lazy { KeptPages({ folder }) { 5_000L } }

    @Test
    fun `keeps a page as it came, smaller`() {
        val html = "<p>It hums. Ünï █</p>".repeat(500)
        pages.write("scp-2", "scp-2", html)
        assertEquals(html, pages.read("scp-2")?.html)
        assertEquals(5_000L, pages.read("scp-2")?.time)
        assertEquals(true, folder.listFiles()!!.single().length() < html.length / 10)
    }

    @Test
    fun `keeps the parts of a file with it`() {
        // A sign that ends a page here is no sign of the page's.
        pages.write("scp-2", "scp-2", "first\u0000", listOf("second", "third"))
        assertEquals("first\uFFFD", pages.read("scp-2")?.html)
        assertEquals(listOf("second", "third"), pages.read("scp-2")?.parts)
        pages.write("scp-2", "scp-2", "alone")
        assertEquals(emptyList<String>(), pages.read("scp-2")?.parts)
    }

    @Test
    fun `a damaged page counts as none, wherever it was cut`() {
        pages.write("scp-2", "scp-2", "<p>It hums.</p>".repeat(50))
        val file = folder.listFiles()!!.single()
        val whole = file.readBytes()
        for (size in whole.indices) {
            file.writeBytes(whole.copyOf(size))
            assertNull("cut at $size", pages.read("scp-2"))
            assertFalse(file.exists())
        }
    }

    @Test
    fun `half a new page never harms the old one`() {
        pages.write("scp-2", "scp-2", "old")
        // As after a stop in the middle of writing.
        File(folder, "scp-2.html.gz.new").writeText("half")
        assertEquals("old", pages.read("scp-2")?.html)
        pages.write("scp-2", "scp-2", "new")
        assertEquals("new", pages.read("scp-2")?.html)
        assertEquals(1, folder.listFiles()!!.size)
    }

    @Test
    fun `nothing can be written, and nothing breaks`() {
        val blocked = temporary.newFile("blocked")
        val pages = KeptPages({ blocked }) { 0L }
        pages.write("scp-4000", "taboo", "text")
        pages.markRevised("taboo", true)
        assertNull(pages.read("scp-4000"))
        assertFalse(pages.isRevised("taboo"))
    }

    @Test
    fun `a name that isn't a page's never leads to a file`() {
        pages.write("scp-2", "scp-2", "text")
        File(folder, "scp-2.html.gz").copyTo(File(temporary.root, "secret.html.gz"))
        assertNull(pages.read("../secret"))
        File(folder, "scp-3.to").writeText("../secret")
        assertNull(pages.read("scp-3"))
    }

    @Test
    fun `an address that no longer leads elsewhere gives its own page`() {
        pages.write("scp-3", "taboo", "elsewhere")
        assertEquals("elsewhere", pages.read("scp-3")?.html)
        pages.write("scp-3", "scp-3", "its own")
        assertEquals("its own", pages.read("scp-3")?.html)
        assertEquals("elsewhere", pages.read("taboo")?.html)
    }
}
