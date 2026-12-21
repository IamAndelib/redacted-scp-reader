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
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.TableCell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
        screen.onNodeWithText("Expand table").assertDoesNotExist()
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
        screen.onNodeWithText("Lamp 3").assertIsDisplayed()
        // The preview holds the first four rows.
        screen.onNodeWithText("Lamp 4").assertDoesNotExist()
    }

    @Test
    fun `the arrows move one column at a time, and the fades follow`() {
        show(wide)
        screen.onNodeWithTag("fade-start").assertDoesNotExist()
        screen.onNodeWithTag("fade-end").assertExists()
        screen.onNodeWithContentDescription("Previous column").assertDoesNotExist()
        val first = screen.onNodeWithText("Name").getBoundsInRoot()
        screen.onNodeWithContentDescription("Next column").performClick()
        screen.waitForIdle()
        // The second column now starts where the first, which stays, ends.
        assertEquals(first.right.value, screen.onNodeWithText("Column number 2").getBoundsInRoot().left.value, 2f)
        screen.onNodeWithTag("fade-start").assertExists()
        screen.onNodeWithContentDescription("Previous column").performClick()
        screen.waitForIdle()
        assertEquals(first.right.value, screen.onNodeWithText("Column number 1").getBoundsInRoot().left.value, 2f)
        screen.onNodeWithTag("fade-start").assertDoesNotExist()
        repeat(10) {
            val next = screen.onAllNodesWithContentDescription("Next column")
            if (next.fetchSemanticsNodes().isNotEmpty()) next.onFirst().performClick()
            screen.waitForIdle()
        }
        screen.onAllNodesWithText("A long cell, number 8").onFirst().assertIsDisplayed()
        screen.onNodeWithTag("fade-end").assertDoesNotExist()
    }

    @Test
    fun `expand shows the whole table sideways, and back returns to the card`() {
        show(wide)
        screen.onNodeWithText("Expand table").performClick()
        screen.onNodeWithText("Lamp 6").assertExists()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, screen.activity.requestedOrientation)
        screen.onNodeWithContentDescription("Close").performClick()
        screen.onNodeWithText("Lamp 6").assertDoesNotExist()
        screen.onNodeWithText("Expand table").assertIsDisplayed()
        // "Unspecified" would leave a phone with rotation locked lying sideways: the reader's own rotation comes back.
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_USER, screen.activity.requestedOrientation)
    }

    @Test
    fun `closing the table gives back the orientation the app asked for before`() {
        screen.runOnUiThread { screen.activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
        show(wide)
        screen.onNodeWithText("Expand table").performClick()
        screen.onNodeWithContentDescription("Close").performClick()
        screen.onNodeWithText("Expand table").assertIsDisplayed()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, screen.activity.requestedOrientation)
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
        screen.onNodeWithText("Expand table").assertIsDisplayed()
        heights.clear()
        room = 340.dp
        screen.waitForIdle()
        screen.onNodeWithText("Expand table").assertIsDisplayed()
        assertTrue(heights.toString(), heights.isNotEmpty() && heights.none { it == 0 })
    }
}
