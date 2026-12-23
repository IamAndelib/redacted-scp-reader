package app.redacted.reader.reader

import app.redacted.reader.model.Block
import org.junit.Assert.assertEquals
import org.junit.Test

/** The page's list holds an open fold's blocks one by one, so a big fold is never built in one go. */
class PageRowsTest {
    private val inner = Block.Collapsible("+ Inner", "- Inner", listOf(text("C")))
    private val fold = Block.Collapsible("+ Warning", "- Warning", listOf(text("A"), inner, text("B")))
    private val page = listOf(text("Top"), fold, text("End"))

    private fun List<PageRow>.shape() = map { row ->
        val what = if (row is BlockRow) "block" else "end"
        "$what ${row.path.joinToString(".")} in ${row.frames.joinToString(",") { it.path.joinToString(".") }}"
    }

    @Test
    fun `a closed fold is one row`() = assertEquals(listOf("block 0 in ", "block 1 in ", "block 2 in "), pageRows(page) { false }.shape())

    @Test
    fun `an open fold is its heading, a row for each of its blocks, and its end`() = assertEquals(
        listOf("block 0 in ", "block 1 in ", "block 1.0 in 1", "block 1.1 in 1", "block 1.2 in 1", "end 1 in 1", "block 2 in "),
        pageRows(page) { it == listOf(1) }.shape(),
    )

    @Test
    fun `an open fold inside an open fold opens out the same way`() = assertEquals(
        listOf("block 0 in ", "block 1 in ", "block 1.0 in 1", "block 1.1 in 1", "block 1.1.0 in 1,1.1", "end 1.1 in 1,1.1", "block 1.2 in 1", "end 1 in 1", "block 2 in "),
        pageRows(page) { true }.shape(),
    )

    @Test
    fun `a fold that warns says so to every row inside it`() {
        val rows = pageRows(page) { true }
        assertEquals(listOf(FoldKind.WARNING), rows.first { it.path == listOf(1, 0) }.frames.map { it.kind })
    }

    @Test
    fun `only a fold opened out as rows draws its heading alone`() {
        val rows = pageRows(page) { true }.filterIsInstance<BlockRow>()
        assertEquals(listOf(listOf(1), listOf(1, 1)), rows.filter { it.flat }.map { it.path })
    }

    @Test
    fun `the first row of a fold knows it is first, and keys are all different`() {
        val rows = pageRows(page) { true }
        assertEquals(listOf(listOf(1, 0), listOf(1, 1, 0)), rows.filterIsInstance<BlockRow>().filter { it.first && it.frames.isNotEmpty() }.map { it.path })
        assertEquals(rows.size, rows.map { it.key }.toSet().size)
    }

    @Test
    fun `a run of withheld parts is one row, as on the page`() {
        val withheld = listOf(Block.Unsupported("<a/>"), Block.Unsupported("<b/>"), text("After"))
        assertEquals(listOf("block 0 in ", "block 2 in "), pageRows(withheld) { false }.shape())
    }
}
