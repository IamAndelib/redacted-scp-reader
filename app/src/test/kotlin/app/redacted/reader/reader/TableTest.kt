package app.redacted.reader.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.Span
import app.redacted.reader.model.TableCell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TableTest : ScreenTest() {
    private fun show(table: Block.Table, onLink: (LinkTarget) -> Unit = {}) = screen.setContent {
        RedactedTheme { Column(Modifier.width(360.dp)) { BlockView(table, actions(onLink)) } }
    }

    /** The table alone, as the full table shows it: it slides when it doesn't fit (on the page it is a still card). */
    private fun alone(table: Block.Table) = screen.setContent {
        RedactedTheme { Column(Modifier.width(360.dp)) { TableView(table, actions()) } }
    }

    private fun cell(text: String, header: Boolean = false, columns: Int = 1, rows: Int = 1) = TableCell(listOf(text(text)), header, columns, rows)

    private val tests = Block.Table(
        listOf(
            listOf(cell("Test", true), cell("Light (lx)", true), cell("Moved (m)", true)),
            listOf(cell("B-1"), cell("300"), cell("0.0")),
            listOf(cell("B-2"), cell("0"), cell("2.1")),
            listOf(cell("B-3"), cell("12"), cell("—")),
        ),
    )

    @Test
    fun `shows every cell, and numbers line up on the right`() {
        show(tests)
        listOf("Test", "Light (lx)", "B-2", "300", "2.1").forEach { screen.onNodeWithText(it).assertIsDisplayed() }
        // The words themselves, not the cells around them.
        val (big, small) = listOf("300", "0").map { screen.onNodeWithText(it, useUnmergedTree = true).getBoundsInRoot() }
        assertEquals(big.right.value, small.right.value, 1f)
        assertTrue(small.left > big.left)
        // What wasn't measured lines up with the numbers too.
        assertEquals(
            screen.onNodeWithText("2.1", useUnmergedTree = true).getBoundsInRoot().right.value,
            screen.onNodeWithText("—", useUnmergedTree = true).getBoundsInRoot().right.value,
            1f,
        )
    }

    @Test
    fun `a screen reader hears where each cell is`() {
        show(tests)
        val info = { text: String ->
            screen.onNodeWithText(text).fetchSemanticsNode().config[SemanticsProperties.CollectionItemInfo].run {
                listOf(rowIndex, rowSpan, columnIndex, columnSpan)
            }
        }
        assertEquals(listOf(2, 1, 1, 1), info("0"))
        assertEquals(listOf(0, 1, 2, 1), info("Moved (m)"))
    }

    @Test
    fun `a table wider than the screen slides sideways, and its first column stays`() {
        val wide = Block.Table(
            listOf(
                listOf(cell("Name", true)) + (1..8).map { cell("Column number $it", true) },
                listOf(cell("Lamp")) + (1..8).map { cell("A long cell, number $it") },
            ),
        )
        alone(wide)
        screen.onNodeWithText("A long cell, number 8").assertIsNotDisplayed()
        val before = screen.onNodeWithText("Lamp").getBoundsInRoot()
        // From the middle: the arrow at the right edge takes taps.
        repeat(8) { screen.onNodeWithTag("table").performTouchInput { swipeLeft(startX = centerX, endX = left) } }
        screen.onNodeWithText("A long cell, number 8").assertIsDisplayed()
        screen.onNodeWithText("Lamp").assertIsDisplayed()
        assertEquals(before.left.value, screen.onNodeWithText("Lamp").getBoundsInRoot().left.value, 1f)
    }

    @Test
    fun `cells that span keep their words, and links in cells work`() {
        val links = mutableListOf<LinkTarget>()
        show(
            Block.Table(
                listOf(
                    listOf(cell("Lamp", header = true, columns = 2)),
                    listOf(cell("Room", rows = 2), TableCell(listOf(Block.Paragraph(listOf(Span.Link("/scp-0001", words("Dry"))))))),
                    listOf(cell("Dark")),
                ),
            ),
            links::add,
        )
        listOf("Lamp", "Room", "Dark").forEach { screen.onNodeWithText(it).assertIsDisplayed() }
        screen.onNodeWithText("Dry").performFirstLinkClick()
        assertEquals(listOf(LinkTarget.File("scp-0001")), links)
    }

    @Test
    fun `a bold label in a cell is not the name of a section`() {
        show(Block.Table(listOf(listOf(TableCell(listOf(bold("Note:")))))))
        screen.onAllNodesWithText("Note:", substring = true).fetchSemanticsNodes().single()
        screen.onAllNodes(isHeading()).fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
    }

    @Test
    fun `a table inside a cell is shown`() {
        val inner = Block.Table(listOf(listOf(cell("Inner"), cell("42"))))
        show(Block.Table(listOf(listOf(cell("Outer", true), cell("Holds", true)), listOf(cell("Lamp"), TableCell(listOf(inner))))))
        screen.onNodeWithText("Inner").assertIsDisplayed()
    }

    @Test
    fun `a cell spanning a thousand columns takes the table's width, no more`() {
        val table = Block.Table(
            listOf(
                listOf(cell("Name", true), cell("Kind", true)),
                listOf(
                    cell(
                        List(60) {
                            "word"
                        }.joinToString(" "),
                        columns = 1000,
                    ),
                ),
            ),
        )
        assertEquals(2, Grid(table).columns)
        show(table)
        screen.onNodeWithText("Name").assertIsDisplayed()
    }

    @Test
    fun `a very wide table still opens`() {
        // Wider than a layout can measure: 1,200 columns of the widest kind.
        alone(Block.Table(listOf((1..1200).map { cell(List(30) { "long" }.joinToString(" ")) })))
        screen.onNodeWithTag("table").assertIsDisplayed()
    }

    @Test
    fun `a number with a link or a footnote keeps them`() {
        val links = mutableListOf<LinkTarget>()
        show(
            Block.Table(
                listOf(
                    listOf(cell("Test", true), cell("Count", true)),
                    listOf(cell("B-1"), TableCell(listOf(Block.Paragraph(listOf(Span.Link("/scp-0173", words("173"))))))),
                ),
            ),
            links::add,
        )
        screen.onNodeWithText("173").performFirstLinkClick()
        assertEquals(listOf(LinkTarget.File("scp-0173")), links)
    }

    @Test
    fun `folds in two cells open one at a time`() {
        fun fold(name: String) = TableCell(listOf(Block.Collapsible("+ $name", "- $name", listOf(text("Inside $name.")))))
        show(Block.Table(listOf(listOf(fold("first"), fold("second")))))
        screen.onNodeWithText("first").performClick()
        screen.onNodeWithText("Inside first.").assertIsDisplayed()
        screen.onAllNodesWithText("Inside second.").assertCountEquals(0)
    }

    @Test
    fun `the first column covers what slides under it, down the whole row`() {
        val wide = Block.Table(
            listOf(listOf(cell("Lamp")) + (1..8).map { cell(List(12) { "tall" }.joinToString(" ") + " $it") }),
        )
        alone(wide)
        val row = screen.onNodeWithTag("table").getBoundsInRoot()
        screen.onNodeWithTag("pinned", useUnmergedTree = true).getBoundsInRoot().let {
            assertEquals(
                row.bottom.value - row.top.value,
                it.bottom.value - it.top.value,
                1f,
            )
        }
    }

    @Test
    fun `a long cell across short columns wraps inside the page`() {
        val table = Block.Table(
            listOf(
                listOf(cell("Day", true), cell("Room", true), cell("Seen", true), cell("Kind", true)),
                listOf(cell("1"), cell("4"), cell("No"), cell("Dry")),
                listOf(cell(List(60) { "words" }.joinToString(" ") + " end", columns = 4)),
            ),
        )
        show(table)
        // The size of the words, also where the table hides them.
        val width = screen.onNodeWithText("end", substring = true, useUnmergedTree = true).fetchSemanticsNode().size.width
        assertTrue("the long cell is $width px wide", width <= with(screen.density) { 360.dp.roundToPx() })
    }

    @Test
    fun `a wide first column slides with the rest`() {
        val wide = Block.Table(
            listOf(listOf(cell("A first column with many words in it")) + (1..8).map { cell("A long cell, number $it") }),
        )
        alone(wide)
        val before = screen.onNodeWithText("A first column", substring = true).getBoundsInRoot()
        // From the middle: the arrow at the right edge takes taps.
        repeat(8) { screen.onNodeWithTag("table").performTouchInput { swipeLeft(startX = centerX, endX = left) } }
        screen.onNodeWithText("A long cell, number 8").assertIsDisplayed()
        assertTrue(screen.onNodeWithText("A first column", substring = true).getBoundsInRoot().left < before.left)
    }

    @Test
    fun `a row whose first cell spans the table is not covered`() {
        val wide = Block.Table(
            listOf(
                listOf(cell("Lamp")) + (1..8).map { cell("A long cell, number $it") },
                listOf(cell("Seen by nobody at all", columns = 9)),
            ),
        )
        alone(wide)
        val covers = screen.onAllNodesWithTag("pinned", useUnmergedTree = true).fetchSemanticsNodes().map { it.size.height }
        assertEquals(2, covers.size)
        assertTrue("covers $covers", covers[0] > 0 && covers[1] == 0)
    }

    private val big = Block.Table(
        listOf(listOf(cell("Room", true)) + (1..8).map { cell("Column number $it", true) }) +
            (1..20).map { r -> listOf(cell("Room $r")) + (1..8).map { cell("Cell $it of row $r") } },
    )

    private fun full() = screen.setContent {
        RedactedTheme { Box(Modifier.size(360.dp, 420.dp)) { TableView(big, actions(), pan = true) } }
    }

    private fun at(text: String) = screen.onNodeWithText(text).getBoundsInRoot()

    @Test
    fun `the full table pans both ways at once, its heading row and row names staying`() {
        full()
        val heading = at("Column number 2")
        val name = at("Room 3")
        val body = at("Cell 2 of row 3")
        screen.onNodeWithTag("table").performTouchInput { swipe(Offset(centerX, centerY), Offset(centerX - 150f, centerY - 150f), 300) }
        screen.waitForIdle()
        val moved = at("Cell 2 of row 3")
        assertTrue("moved sideways: $body to $moved", moved.left < body.left - 20.dp)
        assertTrue("moved up: $body to $moved", moved.top < body.top - 20.dp)
        // The heading row slides sideways only, the row names up and down only.
        assertEquals(heading.top.value, at("Column number 2").top.value, 1f)
        assertEquals(name.left.value, at("Room 3").left.value, 1f)
    }

    @Test
    fun `every other row of the full table is shaded`() {
        full()
        val picture = screen.onNodeWithTag("table").captureToImage().asAndroidBitmap()
        val table = screen.onNodeWithTag("table").getBoundsInRoot()
        // A point in the room round the cell's words, just inside its top corner (the node is the whole cell).
        val ground = { text: String ->
            val cell = at(text)
            with(screen.density) {
                picture.getPixel((cell.left - table.left + 3.dp).roundToPx(), (cell.top - table.top + 3.dp).roundToPx())
            }
        }
        assertNotEquals(ground("Room 1"), ground("Room 2"))
        assertEquals(ground("Room 1"), ground("Room 3"))
    }
}
