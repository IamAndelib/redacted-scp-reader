package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.Span
import app.redacted.reader.model.TableCell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TableTest : ScreenTest() {
    private fun show(table: Block.Table, onLink: (LinkTarget) -> Unit = {}) = screen.setContent {
        RedactedTheme { Column(Modifier.width(360.dp)) { BlockView(table, actions(onLink)) } }
    }

    private fun cell(text: String, header: Boolean = false, columns: Int = 1, rows: Int = 1) =
        TableCell(listOf(text(text)), header, columns, rows)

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
        assertEquals(screen.onNodeWithText("2.1", useUnmergedTree = true).getBoundsInRoot().right.value, screen.onNodeWithText("—", useUnmergedTree = true).getBoundsInRoot().right.value, 1f)
    }

    @Test
    fun `a screen reader hears where each cell is`() {
        show(tests)
        val info = { text: String ->
            screen.onNodeWithText(text).fetchSemanticsNode().config[SemanticsProperties.CollectionItemInfo].run { listOf(rowIndex, rowSpan, columnIndex, columnSpan) }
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
        show(wide)
        screen.onNodeWithText("A long cell, number 8").assertIsNotDisplayed()
        val before = screen.onNodeWithText("Lamp").getBoundsInRoot()
        repeat(4) { screen.onNodeWithTag("table").performTouchInput { swipeLeft() } }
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
                    listOf(cell("Room", rows = 2), TableCell(listOf(Block.Paragraph(listOf(Span.Link("/scp-0001", words("Dry")))))) ),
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
}
