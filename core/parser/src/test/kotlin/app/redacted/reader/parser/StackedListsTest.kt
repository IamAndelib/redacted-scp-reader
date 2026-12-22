package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Tab
import app.redacted.reader.model.plainText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lists of links set under each other, as most "More by" folds have them. */
class StackedListsTest {
    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")
    private fun kinds(html: String) = parse(html).map { it::class.simpleName }
    private fun rows(vararg names: String) = names.joinToString("") { """<tr><td><a href="/${it.lowercase()}">$it</a></td><td>Rating: 12</td></tr>""" }
    private fun titled(title: String, vararg names: String) = """<div class="list-pages-box"><table class="wiki-content-table"><tr><th colspan="2">$title</th></tr>${rows(*names)}</table></div>"""

    private fun Tab.names() = blocks.filterIsInstance<Block.Table>().flatMap { it.rows }.map { row ->
        (row.first().blocks.single() as Block.Paragraph).spans.plainText()
    }

    @Test
    fun `titled lists of links under each other are tabs, named by their titles`() {
        val tabs = parse(titled("Files", "Lamp", "Door") + titled("Tales", "Stairs")).single() as Block.Tabs
        assertTrue(tabs.columns)
        assertEquals(listOf("Files", "Tales"), tabs.tabs.map { it.title })
        assertEquals(listOf(listOf("Lamp", "Door"), listOf("Stairs")), tabs.tabs.map { it.names() })
    }

    @Test
    fun `lists with the same title share a tab, also one that is empty`() {
        val tabs = parse(titled("Files", "Lamp") + titled("Files", "Door") + titled("Tales", "Stairs") + titled("Tales")).single() as Block.Tabs
        assertEquals(listOf("Files", "Tales"), tabs.tabs.map { it.title })
        assertEquals(listOf("Lamp", "Door"), tabs.tabs[0].names())
    }

    @Test
    fun `a bold line names the list under it, and names of columns stay in it`() {
        fun named(title: String, vararg names: String) = "<p><strong>$title</strong></p><table><tr><th>Page</th><th>With</th></tr>${rows(*names)}</table>"
        val tabs = parse(named("Files", "Lamp") + named("Tales", "Stairs")).single() as Block.Tabs
        assertEquals(listOf("Files", "Tales"), tabs.tabs.map { it.title })
        assertEquals(listOf("Page", "Lamp"), tabs.tabs[0].names())
    }

    @Test
    fun `what stands around the lists stays where it is`() {
        assertEquals(
            listOf("Paragraph", "Tabs", "Paragraph"),
            kinds("<p><strong>More by Ann</strong></p>" + titled("Files", "Lamp") + titled("Tales", "Stairs") + "<p>That is all.</p>"),
        )
    }

    @Test
    fun `one list, lists of one title and tables that aren't lists of links stay tables`() {
        assertEquals(listOf("Table"), kinds(titled("Files", "Lamp")))
        assertEquals(listOf("Table", "Table"), kinds(titled("Files", "Lamp") + titled("Files", "Door")))
        fun log(title: String) = """<table><tr><th colspan="2">$title</th></tr><tr><td>Noon</td><td>It hums, see <a href="/lamp">the lamp</a>.</td></tr></table>"""
        assertEquals(listOf("Table", "Table"), kinds(log("Test 1") + log("Test 2")))
        assertEquals(listOf("Table", "Paragraph", "Table"), kinds(titled("Files", "Lamp") + "<p>And then:</p>" + titled("Tales", "Stairs")))
    }

    @Test
    fun `a title that leads somewhere keeps its link, so its list stays a table`() = assertEquals(listOf("Table", "Table"), kinds(titled("""<a href="/hub">Files</a>""", "Lamp") + titled("Tales", "Stairs")))
}
