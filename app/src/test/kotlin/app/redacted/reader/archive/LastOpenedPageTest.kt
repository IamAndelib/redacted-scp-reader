package app.redacted.reader.archive

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.data.ArchiveView
import app.redacted.reader.designsystem.RedactedTheme
import org.junit.Assert.assertEquals
import org.junit.Test

class LastOpenedPageTest : ScreenTest() {
    private val done = mutableListOf<String>()
    private var view by mutableStateOf(ArchiveView.FOLDERS)

    private fun show() {
        val opened = (10..40).map { "scp-0$it" }.toTypedArray()
        val actions = ArchiveActions({ view = it }, {}, { slug, _ -> done += slug }, {}, { done += "back" }, {}, { done += "clear" })
        screen.setContent { RedactedTheme { LastOpenedPage(madeUpStacks(*opened), view, actions) } }
    }

    @Test
    fun `every opened file is there in each view`() {
        show()
        screen.onNodeWithText("31 files").assertExists()
        ArchiveView.entries.forEach {
            screen.runOnUiThread { view = it }
            val last = hasContentDescription("SCP-040,", substring = true)
            screen.onNode(hasScrollToIndexAction()).performScrollToNode(last)
            screen.onNode(last).performClick()
        }
        assertEquals(List(3) { "scp-040" }, done)
    }

    @Test
    fun `the history is cleared only after a yes`() {
        show()
        screen.onNodeWithText("Clear history").assertHeightIsAtLeast(48.dp).performClick()
        screen.onNodeWithText("Keep").performClick()
        screen.onAllNodesWithText("Clear history?").assertCountEquals(0)
        assertEquals(emptyList<String>(), done)
        screen.onNodeWithText("Clear history").performClick()
        screen.onNodeWithText("Clear").performClick()
        screen.onAllNodesWithText("Clear history?").assertCountEquals(0)
        assertEquals(listOf("clear"), done)
    }

    @Test
    fun `the way back`() {
        show()
        screen.onNodeWithContentDescription("Back").performClick()
        screen.waitForIdle()
        assertEquals(listOf("back"), done)
    }
}
