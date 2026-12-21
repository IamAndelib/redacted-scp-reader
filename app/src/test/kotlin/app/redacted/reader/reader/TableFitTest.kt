package app.redacted.reader.reader

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TableFitTest {
    @Test
    fun `a table fits when its longest words do`() {
        assertTrue(fits(least = 300, most = 2000, columns = 4, room = 340))
        assertFalse(fits(least = 341, most = 341, columns = 2, room = 340))
    }

    @Test
    fun `more than five columns of long cells don't fit, even when their words would`() {
        assertFalse(fits(least = 300, most = 900, columns = 6, room = 340))
        assertTrue(fits(least = 300, most = 600, columns = 6, room = 340))
    }

    @Test
    fun `columns that fit whole get their whole width, and the rest of the page in proportion`() {
        assertArrayEquals(intArrayOf(150, 250), fitColumns(intArrayOf(20, 40), intArrayOf(60, 100), 400))
    }

    @Test
    fun `columns that must wrap share the room as a browser does, never below their longest word`() {
        // 100 to share beyond the longest words, 300 more wanted: each gets a third of what it wants beyond its words.
        assertArrayEquals(intArrayOf(50, 150), fitColumns(intArrayOf(20, 80), intArrayOf(110, 290), 200))
        val widths = fitColumns(intArrayOf(30, 30, 30), intArrayOf(30, 900, 30), 120)
        assertEquals(120, widths.sum())
        assertTrue(widths.all { it >= 30 })
    }

    private fun cell(text: String, header: Boolean = false) = app.redacted.reader.model.TableCell(listOf(text(text)), header)
    private fun table(vararg first: String) = Grid(
        app.redacted.reader.model.Block.Table(
            listOf(listOf(cell("Name", true), cell("Seen", true))) + first.map {
                listOf(cell(it), cell("x"))
            },
        ),
    )

    @Test
    fun `a first column of short labels, all different, names the rows`() = assertTrue(table("B-1", "B-2", "The north room").namesRows)

    @Test
    fun `a label longer than 24 letters, or two the same, or an empty one, don't name rows`() {
        assertFalse(table("B-1", "A label of more than twenty-four letters").namesRows)
        assertFalse(table("B-1", "B-1").namesRows)
        assertFalse(table("B-1", " ").namesRows)
    }
}
