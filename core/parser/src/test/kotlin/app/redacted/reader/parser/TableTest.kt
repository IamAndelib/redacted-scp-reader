package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.model.Tab
import app.redacted.reader.model.TableCell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The structures are the wiki's tables; the words are made up. */
class TableTest {
    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")

    private fun cell(text: String, header: Boolean = false, columns: Int = 1, rows: Int = 1) =
        TableCell(listOf(Block.Paragraph(listOf(Span.Text(text)))), header, columns, rows)

    @Test
    fun `reads a wiki table with its header`() {
        val table = parse(
            """<table class="wiki-content-table"><tr><th>Test</th><th>Moved (m)</th></tr>
               <tr><td>B-1</td><td>0.0</td></tr><tr><td><a href="/scp-0001">B-2</a></td><td>██</td></tr></table>""",
        ).single()
        assertEquals(
            Block.Table(
                listOf(
                    listOf(cell("Test", header = true), cell("Moved (m)", header = true)),
                    listOf(cell("B-1"), cell("0.0")),
                    listOf(TableCell(listOf(Block.Paragraph(listOf(Span.Link("/scp-0001", listOf(Span.Text("B-2"))))))), cell("██")),
                ),
            ),
            table,
        )
    }

    @Test
    fun `reads cells that span columns and rows`() {
        val table = parse(
            """<table class="wiki-content-table"><tr><th colspan="2">Lamp</th></tr>
               <tr><td rowspan="2">Room</td><td>Dry</td></tr><tr><td>Dark</td></tr></table>""",
        ).single() as Block.Table
        assertEquals(cell("Lamp", header = true, columns = 2), table.rows[0][0])
        assertEquals(cell("Room", rows = 2), table.rows[1][0])
        assertEquals(1, table.rows[2].size)
    }

    @Test
    fun `odd spans are read as one`() {
        val table = parse("""<table><tr><td colspan="0">A</td><td colspan="x">B</td><td rowspan="9999">C</td></tr></table>""").single() as Block.Table
        assertEquals(listOf(1, 1), table.rows[0].take(2).map { it.columnSpan })
        assertTrue(table.rows[0][2].rowSpan in 1..1000)
    }

    @Test
    fun `reads the rows of a table's head, body and foot in order`() {
        val table = parse(
            """<table><thead><tr><th>A</th></tr></thead><tbody><tr><td>B</td></tr></tbody><tfoot><tr><td>C</td></tr></tfoot></table>""",
        ).single() as Block.Table
        assertEquals(listOf("A", "B", "C"), table.rows.map { ((it[0].blocks[0] as Block.Paragraph).spans[0] as Span.Text).text })
    }

    @Test
    fun `a cell holds blocks, also another table`() {
        val table = parse(
            """<table><tr><td><p>One.</p><p>Two.</p></td><td><table class="wiki-content-table"><tr><td>Inner</td></tr></table></td></tr></table>""",
        ).single() as Block.Table
        assertEquals(2, table.rows[0][0].blocks.size)
        assertTrue(table.rows[0][1].blocks.single() is Block.Table)
    }

    @Test
    fun `a table without cells shows nothing, as on the wiki`() {
        assertEquals(emptyList<Block>(), parse("""<table class="wiki-content-table"></table><table><tr></tr></table>"""))
    }

    @Test
    fun `no words are lost`() {
        val html = """<div id="page-content"><table class="wiki-content-table"><tr><th>Test</th></tr><tr><td>It <em>hums</em>.</td></tr></table></div>"""
        val blocks = WikidotParser().parse(html)
        assertEquals(emptyList<String>(), lostWords(html, blocks))
        assertTrue(blocks.none { it.hasUnsupported() })
    }

    private fun list(vararg items: String) = Block.ListBlock(false, items.map { listOf(Block.Paragraph(listOf(Span.Text(it)))) })
    private fun ul(vararg items: String) = items.joinToString("", "<ul>", "</ul>") { "<li>$it</li>" }

    @Test
    fun `lists side by side in a table are columns of lists, named by their bold lines`() = assertEquals(
        listOf(Block.Tabs(listOf(Tab("Tales", listOf(list("The Lamp", "The Door"))), Tab("Files", listOf(list("SCP-0001")))), columns = true)),
        parse("""<table><tr><td><strong>Tales</strong>${ul("The Lamp", "The Door")}</td><td><strong>Files</strong>${ul("SCP-0001")}</td></tr></table>"""),
    )

    @Test
    fun `a heading row above the lists names them`() = assertEquals(
        listOf(Block.Tabs(listOf(Tab("Tales", listOf(list("The Lamp"))), Tab("Files", listOf(list("SCP-0001")))), columns = true)),
        parse("""<table><tr><th>Tales</th><th>Files</th></tr><tr><td>${ul("The Lamp")}</td><td>${ul("SCP-0001")}</td></tr></table>"""),
    )

    @Test
    fun `lists without a name are numbered`() = assertEquals(
        listOf("1", "2"),
        (parse("""<table><tr><td>${ul("A")}</td><td>${ul("B")}</td></tr></table>""").single() as Block.Tabs).tabs.map { it.title },
    )

    @Test
    fun `a real table stays a table, and so do one list or five`() {
        assertTrue(parse("""<table><tr><th>Name</th><th>Seen</th></tr><tr><td>Lamp</td><td>Twice</td></tr></table>""").single() is Block.Table)
        assertTrue(parse("""<table><tr><td>${ul("A")}</td></tr></table>""").single() is Block.Table)
        assertTrue(parse("<table><tr>" + (1..5).joinToString("") { "<td>${ul("A$it")}</td>" } + "</tr></table>").single() is Block.Table)
        // Two rows of lists are a table of lists.
        assertTrue(parse("""<table><tr><td>${ul("A")}</td><td>${ul("B")}</td></tr><tr><td>${ul("C")}</td><td>${ul("D")}</td></tr></table>""").single() is Block.Table)
    }
}
