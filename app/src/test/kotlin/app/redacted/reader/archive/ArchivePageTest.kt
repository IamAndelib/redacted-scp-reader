package app.redacted.reader.archive

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.data.ArchiveView
import app.redacted.reader.designsystem.RedactedTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        { done += "last" },
        onJokes = { done += "jokes" },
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
        screen.waitForIdle()
        assertEquals(listOf("scp-006", "a-quiet-tale"), done)
    }

    @Test
    fun `a series opens by its heading, a file by its folder`() {
        archive(madeUpStacks())
        screen.onNodeWithText("Series II").performClick()
        screen.onNodeWithContentDescription("SCP-1000, The Humming Shed, Safe").performClick()
        screen.waitForIdle()
        assertEquals(listOf("series 1", "scp-1000"), done)
    }

    @Test
    fun `every series is there in each view`() {
        archive(madeUpStacks())
        ArchiveView.entries.forEach {
            screen.waitForIdle()
            screen.runOnUiThread { view = it }
            screen.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(heading("Series X"))
            screen.onNodeWithText("Series X").performClick()
        }
        screen.waitForIdle()
        assertEquals(List(3) { "series 9" }, done)
    }

    @Test
    fun `the jokes stand after the series in each view, and lead to all of them`() {
        archive(madeUpStacks(jokes = MadeUpJokes))
        ArchiveView.entries.forEach {
            screen.waitForIdle()
            screen.runOnUiThread { view = it }
            screen.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(heading("Joke files"))
            screen.onNodeWithText("Joke files").performClick()
        }
        screen.waitForIdle()
        assertEquals(List(3) { "jokes" }, done)
    }

    @Test
    fun `without their list there is no shelf for jokes`() {
        archive(madeUpStacks())
        screen.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(heading("Series X"))
        screen.onAllNodesWithText("Joke files").assertCountEquals(0)
    }

    @Test
    fun `every view of the jokes says their number with its letter, and opens them`() {
        screen.setContent { RedactedTheme { JokesPage(madeUpStacks("scp-005-j", jokes = MadeUpJokes), view, actions) } }
        screen.onNodeWithText("13 files. None of this happened.").assertExists()
        ArchiveView.entries.forEach {
            screen.waitForIdle()
            screen.runOnUiThread { view = it }
            screen.onNodeWithContentDescription("SCP-005-J, The Humming Shed, Joke file, opened").performClick()
        }
        screen.waitForIdle()
        assertEquals(List(3) { "scp-005-j" }, done)
    }

    private fun heading(text: String) = androidx.compose.ui.test.hasText(text)

    @Test
    fun `the view is switched, and said`() {
        archive(madeUpStacks("scp-006"))
        screen.onNodeWithContentDescription("List").performClick()
        screen.waitForIdle()
        assertEquals(ArchiveView.LIST, view)
        screen.onNodeWithContentDescription("List").assertIsSelected()
        screen.onNodeWithContentDescription("SCP-006, Lamp, Keter, opened").assertHasClickAction()
    }

    @Test
    fun `without the wiki's lists every number is there with its class`() {
        archive(madeUpStacks(listed = false))
        screen.onNodeWithContentDescription("SCP-001, Explained").performClick()
        screen.waitForIdle()
        assertEquals(listOf("scp-001"), done)
    }

    @Test
    fun `an unassigned number can't be opened`() {
        series(0)
        screen.onNodeWithContentDescription("SCP-003, Unassigned").assertHasNoClickAction()
        listOf(ArchiveView.TABLE, ArchiveView.LIST).forEach {
            screen.waitForIdle()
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
        screen.waitForIdle()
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
            screen.waitForIdle()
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
        screen.waitForIdle()
        assertEquals(listOf("query", "back"), done)
    }

    @Test
    fun `with only tales opened, the table has no empty heading`() {
        view = ArchiveView.TABLE
        archive(madeUpStacks("a-quiet-tale"))
        screen.onAllNodesWithText("Last opened").assertCountEquals(0)
    }

    @Test
    fun `picking a hundred or a view leaves the buttons in place, so a screen reader stays on them`() {
        series(0)
        fun buttons() = listOf("100", "Table").map { name ->
            screen.onNode((hasText(name) or hasContentDescription(name)) and isSelectable()).fetchSemanticsNode().id
        }
        val before = buttons()
        screen.onNode(hasText("100") and isSelectable()).performClick()
        screen.waitForIdle()
        assertEquals(before, buttons())
        screen.onNode(hasContentDescription("Table") and isSelectable()).performClick()
        screen.waitForIdle()
        assertEquals(before, buttons())
    }

    @Test
    fun `with large text the last file can be scrolled clear of the query`() {
        view = ArchiveView.LIST
        screen.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                RedactedTheme { SeriesPage(1, madeUpStacks(), view, actions) }
            }
        }
        screen.onNode(hasText("1900") and isSelectable()).performClick()
        screen.onNode(hasScrollToIndexAction()).performScrollToIndex(99)
        repeat(3) { screen.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp() } }
        val last = screen.onNode(hasContentDescription("SCP-1999", substring = true)).fetchSemanticsNode().boundsInRoot
        val query = screen.onNodeWithText("Query the archive").fetchSemanticsNode().boundsInRoot
        assertTrue("$last, $query", last.bottom <= query.top)
    }

    @Test
    fun `back from a hundred leads to the whole series at its place, then out of it`() {
        series(6)
        // Its heading at the top: each hundred before it is a heading and a shelf.
        screen.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex(10)
        screen.onNodeWithText("6500–6599").performClick()
        screen.onNodeWithText("6500").assertIsSelected()
        screen.runOnUiThread { screen.activity.onBackPressedDispatcher.onBackPressed() }
        screen.onNodeWithText("6500").assertIsNotSelected()
        screen.onNodeWithText("6500–6599").assertIsDisplayed()
        screen.onNodeWithText("6500–6599").performClick()
        screen.onNodeWithContentDescription("Back").performClick()
        screen.onNodeWithText("6500–6599").assertIsDisplayed()
        screen.waitForIdle()
        assertEquals(emptyList<String>(), done)
        screen.onNodeWithContentDescription("Back").performClick()
        screen.waitForIdle()
        assertEquals(listOf("back"), done)
    }

    @Test
    fun `a shelf ends after ten folders in a link to all of them`() {
        archive(madeUpStacks())
        val shelf = screen.onAllNodes(isShelf())[1]
        shelf.performScrollToNode(hasContentDescription("Show all, Series II"))
        screen.onNodeWithContentDescription("SCP-1009,", substring = true).assertExists()
        screen.onAllNodesWithContentDescription("SCP-1010,", substring = true).assertCountEquals(0)
        screen.onNodeWithContentDescription("Show all, Series II").assertHeightIsAtLeast(48.dp).performClick()
        screen.waitForIdle()
        assertEquals(listOf("series 1"), done)
    }

    private fun isShelf() = SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)

    @Test
    fun `the arrow of a heading leads where its name does`() {
        archive(madeUpStacks("scp-006"))
        screen.onAllNodesWithTag("shelf-arrow", useUnmergedTree = true).onFirst().performClick()
        screen.onNodeWithText("Last opened").performClick()
        screen.waitForIdle()
        assertEquals(listOf("last", "last"), done)
        val arrow = screen.onAllNodesWithTag("shelf-arrow", useUnmergedTree = true).onFirst().fetchSemanticsNode()
        assertFalse("a button without a name for a screen reader", SemanticsActions.OnClick in arrow.config)
    }

    @Test
    fun `three rows of the table, the last place for all`() {
        view = ArchiveView.TABLE
        archive(madeUpStacks(*(10..40).map { "scp-0$it" }.toTypedArray()))
        val all = screen.onNodeWithContentDescription("Show all, Last opened").getBoundsInRoot()
        val cells = screen.onAllNodes(hasContentDescription(", opened", substring = true))
        cells.assertCountEquals(14)
        assertEquals(cells[13].getBoundsInRoot().top, all.top)
        assertEquals(cells[4].getBoundsInRoot().right, all.right)
        screen.onNodeWithContentDescription("Show all, Last opened").performClick()
        screen.waitForIdle()
        assertEquals(listOf("last"), done)
    }

    @Test
    fun `when they fit the three rows, all are there and nothing leads to more`() {
        view = ArchiveView.TABLE
        archive(madeUpStacks(*(10..24).map { "scp-0$it" }.toTypedArray()))
        screen.onAllNodes(hasContentDescription(", opened", substring = true)).assertCountEquals(15)
        screen.onAllNodesWithContentDescription("Show all, Last opened").assertCountEquals(0)
    }

    @Test
    fun `a hundred begins with three rows or five lines, and opens whole`() {
        view = ArchiveView.TABLE
        series(1)
        screen.onNodeWithContentDescription("SCP-1013,", substring = true).assertExists()
        screen.onAllNodesWithContentDescription("SCP-1014,", substring = true).assertCountEquals(0)
        screen.runOnUiThread { view = ArchiveView.LIST }
        screen.onNodeWithContentDescription("SCP-1004,", substring = true).assertExists()
        screen.onAllNodesWithContentDescription("SCP-1005,", substring = true).assertCountEquals(0)
        screen.onNodeWithContentDescription("Show all, 1000–1099").performClick()
        screen.onNodeWithText("1000").assertIsSelected()
        screen.onNodeWithContentDescription("SCP-1005,", substring = true).assertExists()
    }

    @Test
    fun `the name of a heading and its arrow tapped together open it once`() {
        var opened = 0
        screen.setContent { RedactedTheme { ShelfHeading("Series I", onOpen = { opened++ }) } }
        screen.mainClock.autoAdvance = false
        screen.onNodeWithText("Series I").performClick()
        screen.onNodeWithTag("shelf-arrow", useUnmergedTree = true).performClick()
        screen.mainClock.advanceTimeBy(400)
        assertEquals(1, opened)
    }
}
