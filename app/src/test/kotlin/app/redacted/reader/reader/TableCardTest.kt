package app.redacted.reader.reader

import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.content.pm.ActivityInfo
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.redacted.reader.model.Span
import app.redacted.reader.model.LinkTarget
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.assertIsNotDisplayed
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.TableCell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.runBlocking

class TableCardTest : ScreenTest() {
    private fun show(table: Block.Table) = screen.setContent {
        RedactedTheme { Column(Modifier.width(360.dp)) { BlockView(table, actions()) } }
    }

    private fun cell(text: String, header: Boolean = false) = TableCell(listOf(text(text)), header)

    private val wide = Block.Table(
        listOf(listOf(cell("Name", true)) + (1..8).map { cell("Column number $it", true) }) +
            (1..6).map { r -> listOf(cell("Lamp $r")) + (1..8).map { cell("A long cell, number $it") } },
    )

    @Test
    fun `a table whose words fit is shown whole, wrapping like a browser`() {
        val sentence = "The lamp hums quietly whenever someone stands near it in the dark"
        show(Block.Table(listOf((1..4).map { cell("$sentence $it") })))
        screen.onNodeWithText("Expand table", substring = true).assertDoesNotExist()
        val table = screen.onNodeWithTag("table").getBoundsInRoot()
        (1..4).forEach {
            val words = screen.onNodeWithText("$sentence $it").assertIsDisplayed().getBoundsInRoot()
            assertTrue("column $it ends at ${words.right}, the table at ${table.right}", words.right <= table.right)
        }
    }

    @Test
    fun `a table that can't fit is a card that says what it holds`() {
        show(wide)
        screen.onNodeWithText("Table · 9 columns · 7 rows").assertIsDisplayed()
        screen.onNodeWithText("Expand table · 7 rows").assertIsDisplayed()
    }

    @Test
    fun `a table longer than five rows is a card too, though its words fit`() {
        show(Block.Table((1..12).map { listOf(cell("Lamp $it"), cell("Hums")) }))
        screen.onNodeWithText("Expand table · 12 rows").assertIsDisplayed()
    }

    @Test
    fun `the card is a window five rows high, the table moves in it both ways, its heading and row names staying`() {
        show(wide)
        screen.onNodeWithText("Lamp 4").assertIsDisplayed()
        screen.onNodeWithText("Lamp 6").assertIsNotDisplayed()
        screen.onNodeWithTag("fade-end", useUnmergedTree = true).assertExists()
        screen.onNodeWithTag("fade-bottom", useUnmergedTree = true).assertExists()
        screen.onNodeWithTag("table").performTouchInput { swipeUp() }
        repeat(6) { screen.onNodeWithTag("table").performTouchInput { swipeLeft() } }
        screen.onNodeWithText("Lamp 6").assertIsDisplayed()
        screen.onNodeWithText("Name").assertIsDisplayed()
        screen.onNodeWithText("Column number 8").assertIsDisplayed()
    }

    @Test
    fun `links in the window work`() {
        var opened: LinkTarget? = null
        val linked = TableCell(listOf(Block.Paragraph(listOf(Span.Link("/scp-0001", listOf(Span.Text("See the lamp")))))))
        screen.setContent {
            RedactedTheme {
                Column(Modifier.width(360.dp)) {
                    BlockView(Block.Table(listOf(listOf(linked, cell("x"))) + (1..8).map { listOf(cell("Lamp $it"), cell("Hums")) }), actions().copy(onLink = { opened = it }))
                }
            }
        }
        screen.onNodeWithText("See the lamp").performFirstLinkClick()
        assertTrue("$opened", opened != null)
    }

    @Test
    fun `at the window's end the page carries on`() {
        val page = ScrollState(0)
        screen.setContent {
            RedactedTheme {
                Column(Modifier.width(360.dp).height(500.dp).verticalScroll(page)) {
                    BlockView(Block.Table((1..12).map { listOf(cell("Lamp $it"), cell("Hums")) }), actions())
                    repeat(20) { Text("After the table, line $it.") }
                }
            }
        }
        repeat(4) { screen.onNodeWithTag("table").performTouchInput { swipeUp() } }
        assertTrue("the page moved on: ${page.value}", page.value > 0)
        // Back at the top of the page, the window has stayed at its end.
        screen.runOnIdle { runBlocking { page.scrollTo(0) } }
        screen.onNodeWithText("Lamp 12").assertIsDisplayed()
    }

    @Test
    fun `expand shows the whole table sideways, and back returns to the card`() {
        show(wide)
        screen.onNodeWithText("Expand table · 7 rows").performClick()
        screen.onNodeWithTag("table-title").assertExists()
        // Drawn turned on an upright phone: its title reads from top to bottom.
        val title = screen.onNodeWithTag("table-title").getBoundsInRoot()
        assertTrue("$title", title.bottom - title.top > title.right - title.left)
        screen.onNodeWithContentDescription("Close").performClick()
        screen.onNodeWithTag("table-title").assertDoesNotExist()
        screen.onNodeWithText("Expand table · 7 rows").assertIsDisplayed()
    }

    @Test
    fun `the app is never turned for the table, so nothing has to turn it back`() {
        show(wide)
        screen.onNodeWithText("Expand table · 7 rows").performClick()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, screen.activity.requestedOrientation)
        screen.onNodeWithContentDescription("Close").performClick()
        screen.onNodeWithText("Expand table · 7 rows").assertIsDisplayed()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, screen.activity.requestedOrientation)
    }

    @Test
    fun `a card measured again at another width keeps its height meanwhile, so the page doesn't move`() {
        var room by mutableStateOf(360.dp)
        val heights = mutableListOf<Int>()
        screen.setContent {
            RedactedTheme {
                Box(Modifier.width(room)) {
                    TableBlock(
                        wide,
                        actions(),
                        Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            heights += placeable.height
                            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                        },
                    )
                }
            }
        }
        screen.onNodeWithText("Expand table · 7 rows").assertIsDisplayed()
        heights.clear()
        room = 340.dp
        screen.waitForIdle()
        screen.onNodeWithText("Expand table · 7 rows").assertIsDisplayed()
        assertTrue(heights.toString(), heights.isNotEmpty() && heights.none { it == 0 })
    }
}
