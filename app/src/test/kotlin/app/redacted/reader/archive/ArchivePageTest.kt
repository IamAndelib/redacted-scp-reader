package app.redacted.reader.archive

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import app.redacted.reader.ScreenTest
import app.redacted.reader.data.ArchiveView
import app.redacted.reader.designsystem.RedactedTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchivePageTest : ScreenTest() {
    private val done = mutableListOf<String>()
    private var view by mutableStateOf(ArchiveView.FOLDERS)
    private val actions = ArchiveActions(
        { view = it },
        { done += "series $it" },
        { slug, _ -> done += slug },
        { done += "query" },
        { done += "back" },
    )

    private fun archive(stacks: Stacks) = screen.setContent { RedactedTheme { ArchivePage(stacks, view, actions) } }

    private fun series(series: Int, stacks: Stacks = madeUpStacks()) = screen.setContent { RedactedTheme { SeriesPage(series, stacks, view, actions) } }

    @Test
    fun `without an opened file there is no shelf for it`() {
        archive(madeUpStacks())
        screen.onAllNodesWithText("Last opened").assertCountEquals(0)
        screen.onNodeWithText("Series I").assertExists()
    }

    @Test
    fun `an opened file is on top, and opens again`() {
        archive(madeUpStacks("scp-006", "a-quiet-tale"))
        screen.onNodeWithText("Last opened").assertExists()
        screen.onAllNodesWithContentDescription("SCP-006, Lamp, Keter, opened").onFirst().performClick()
        screen.onNodeWithContentDescription("A quiet tale, opened").performClick()
        assertEquals(listOf("scp-006", "a-quiet-tale"), done)
    }

    @Test
    fun `a series opens by its heading, a file by its folder`() {
        archive(madeUpStacks())
        screen.onNodeWithText("Series II").performClick()
        screen.onNodeWithContentDescription("SCP-1000, The Humming Shed, Safe").performClick()
        assertEquals(listOf("series 1", "scp-1000"), done)
    }

    @Test
    fun `every series is there in each view`() {
        archive(madeUpStacks())
        ArchiveView.entries.forEach {
            screen.runOnUiThread { view = it }
            screen.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(heading("Series X"))
            screen.onNodeWithText("Series X").performClick()
        }
        assertEquals(List(3) { "series 9" }, done)
    }

    private fun heading(text: String) = androidx.compose.ui.test.hasText(text)

    @Test
    fun `the view is switched, and said`() {
        archive(madeUpStacks("scp-006"))
        screen.onNodeWithContentDescription("List").performClick()
        assertEquals(ArchiveView.LIST, view)
        screen.onNodeWithContentDescription("List").assertIsSelected()
        screen.onNodeWithContentDescription("SCP-006, Lamp, Keter, opened").assertHasClickAction()
    }

    @Test
    fun `without the wiki's lists every number is there with its class`() {
        archive(madeUpStacks(listed = false))
        screen.onNodeWithContentDescription("SCP-001, Explained").performClick()
        assertEquals(listOf("scp-001"), done)
    }

    @Test
    fun `an unassigned number can't be opened`() {
        series(0)
        screen.onNodeWithContentDescription("SCP-003, Unassigned").assertHasNoClickAction()
        listOf(ArchiveView.TABLE, ArchiveView.LIST).forEach {
            screen.runOnUiThread { view = it }
            screen.onNodeWithContentDescription("SCP-003, Unassigned").assertHasNoClickAction()
        }
    }

    @Test
    fun `a hundred is picked and let go`() {
        series(6)
        screen.onNodeWithText("6000–6099").assertExists()
        screen.onNodeWithText("6200").performClick()
        screen.onNodeWithText("6200").assertIsSelected()
        screen.onNodeWithContentDescription("SCP-6201", substring = true).performClick()
        screen.onAllNodesWithText("6000–6099").assertCountEquals(0)
        screen.onNodeWithText("6200").performClick()
        screen.onNodeWithText("6000–6099").assertExists()
        assertEquals(listOf("scp-6201"), done)
    }

    @Test
    fun `a heading in a series picks its hundred`() {
        series(0)
        screen.onNodeWithText("100–199").performClick()
        screen.onNodeWithText("100").assertIsSelected()
    }

    @Test
    fun `only what is on screen is made`() {
        series(0)
        view = ArchiveView.TABLE
        val files = SemanticsMatcher("a file") { node ->
            SemanticsActions.OnClick in node.config && hasContentDescription("SCP-", substring = true).matches(node)
        }
        ArchiveView.entries.forEach {
            screen.runOnUiThread { view = it }
            screen.waitForIdle()
            val made = screen.onAllNodes(files).fetchSemanticsNodes().size
            assertTrue("$it: $made", made in 5..150)
        }
    }

    @Test
    fun `the query and the way back`() {
        series(0)
        screen.onNodeWithText("Query the archive").performClick()
        screen.onNodeWithContentDescription("Back").performClick()
        assertEquals(listOf("query", "back"), done)
    }
}
