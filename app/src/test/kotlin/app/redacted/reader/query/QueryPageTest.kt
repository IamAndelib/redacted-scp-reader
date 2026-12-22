package app.redacted.reader.query

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import app.redacted.reader.ScreenTest
import app.redacted.reader.archive.StackFile
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.reader.SolidPress
import app.redacted.reader.reader.pressReaches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QueryPageTest : ScreenTest() {
    private val done = mutableListOf<String>()
    private val actions = QueryActions(
        { slug, _ -> done += "open $slug" },
        { done += "forget $it" },
        { done += "forget all" },
        { done += "back" },
    )
    private val lamp = StackFile("scp-017", 17, "Lamp", ObjectClass.SAFE)
    private val kettle = StackFile("scp-1700", 1700, "Kettle of Fog", ObjectClass.KETER)

    private val field = TextFieldState()

    private fun page(state: QueryState, typed: String = "") {
        field.setTextAndPlaceCursorAtEnd(typed)
        screen.setContent { RedactedTheme { QueryPage(state.copy(asked = field.text.toString()), field, actions) } }
    }

    private fun go() {
        screen.onNode(hasSetTextAction()).performImeAction()
        screen.waitForIdle()
    }

    @Test
    fun `the field is ready to type in`() {
        page(QueryState())
        screen.onNode(hasSetTextAction()).assertIsFocused().performTextInput("7")
        assertEquals("7", field.text.toString())
    }

    @Test
    fun `the last queries are asked again, or cleared`() {
        page(QueryState(last = listOf("plague", "17")))
        screen.onNodeWithText("Last queries").assertExists()
        screen.onNodeWithContentDescription("Clear 17").performClick()
        screen.onNodeWithText("Clear all").performClick()
        screen.waitForIdle()
        assertEquals(listOf("forget 17", "forget all"), done)
        screen.onNodeWithText("plague").performClick()
        screen.waitForIdle()
        assertEquals("plague", field.text.toString())
    }

    @Test
    fun `a last query answers a touch along its whole row, up to the end of the cross`() {
        page(QueryState(last = listOf("plague")))
        val row = screen.onNodeWithText("plague").getBoundsInRoot()
        val cross = screen.onNodeWithContentDescription("Clear plague").getBoundsInRoot()
        assertTrue("$row, $cross", row.right >= cross.right)
    }

    @Test
    fun `an empty record says so`() {
        page(QueryState())
        screen.onNodeWithText("NO QUERIES ON RECORD").assertExists()
        screen.onAllNodesWithText("Clear all").assertCountEquals(0)
    }

    @Test
    fun `a number shows its file, then those that begin with it`() {
        page(QueryState(exact = lamp, files = listOf(kettle)), "17")
        screen.onNodeWithText("EXACT").assertExists()
        screen.onNodeWithText("BEGINS WITH 17").assertExists()
        screen.onNodeWithContentDescription("SCP-1700, Kettle of Fog, Keter").performClick()
        go()
        screen.waitForIdle()
        assertEquals(listOf("open scp-1700", "open scp-017"), done)
    }

    @Test
    fun `Go opens the first title`() {
        page(QueryState(files = listOf(kettle, lamp)), "kettle")
        go()
        screen.waitForIdle()
        assertEquals(listOf("open scp-1700"), done)
    }

    @Test
    fun `Go waits for the file of the last letter typed`() {
        var state by mutableStateOf(QueryState(exact = lamp, asked = "17"))
        screen.setContent { RedactedTheme { QueryPage(state, TextFieldState("1700"), actions) } }
        go()
        screen.waitForIdle()
        assertEquals(emptyList<String>(), done)
        state = QueryState(exact = kettle, asked = "1700")
        screen.waitForIdle()
        assertEquals(listOf("open scp-1700"), done)
    }

    @Test
    fun `corrected words are said aloud`() {
        page(QueryState(files = listOf(kettle), readAs = "kettle"), "ketle")
        screen.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)).assertExists()
        screen.onNodeWithText("READ AS KETTLE").assertExists()
    }

    @Test
    fun `nothing found, and Go does nothing`() {
        page(QueryState(), "zzz")
        screen.onNodeWithText("NO FILE ON RECORD").assertExists()
        go()
        screen.waitForIdle()
        assertEquals(emptyList<String>(), done)
    }

    @Test
    fun `without the wiki's lists only numbers are found`() {
        page(QueryState(hasTitles = false), "lamp")
        screen.onNodeWithText("TITLES NOT ON FILE").assertExists()
        screen.onAllNodesWithText("NO FILE ON RECORD").assertCountEquals(0)
    }

    @Test
    fun `an unassigned number typed in full can be asked for, the list may be older than the file`() {
        page(QueryState(exact = lamp.copy(written = false)), "17")
        screen.onNodeWithContentDescription("SCP-017, Unassigned").assertExists()
        go()
        screen.waitForIdle()
        assertEquals(listOf("open scp-017"), done)
    }

    @Test
    fun `nothing is said about the words until their own answer is there`() {
        screen.setContent { RedactedTheme { QueryPage(QueryState(files = listOf(kettle), exact = lamp, asked = "1"), TextFieldState("17"), actions) } }
        screen.onNodeWithText("BEGINS WITH 1").assertExists()
        screen.onAllNodesWithText("BEGINS WITH 17").assertCountEquals(0)
    }

    @Test
    fun `the first letter doesn't flash that there is no file`() {
        screen.setContent { RedactedTheme { QueryPage(QueryState(), TextFieldState("l"), actions) } }
        screen.onAllNodesWithText("NO FILE ON RECORD").assertCountEquals(0)
    }

    @Test
    fun `a screen reader hears the typed words, and what the field is for only while it is empty`() {
        page(QueryState(), "lamp")
        screen.onNode(hasSetTextAction()).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        screen.runOnUiThread { field.setTextAndPlaceCursorAtEnd("") }
        screen.onNode(hasSetTextAction()).assert(hasText("Number or title"))
    }

    @Test
    fun `until the archive has answered, it doesn't say that nothing was asked`() {
        page(QueryState(last = null), "")
        screen.onAllNodesWithText("NO QUERIES ON RECORD").assertCountEquals(0)
        screen.onNode(hasSetTextAction()).assertExists()
    }

    @Test
    fun `Go right after a letter waits for the answer to that letter`() {
        var state by mutableStateOf(QueryState(exact = lamp, asked = "1"))
        screen.setContent { RedactedTheme { QueryPage(state, field, actions) } }
        screen.runOnUiThread { field.setTextAndPlaceCursorAtEnd("1") }
        val go = screen.onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsActions.OnImeAction].action!!
        // Both in one go, as a keyboard sends them.
        screen.runOnUiThread {
            field.setTextAndPlaceCursorAtEnd("173")
            go()
        }
        screen.waitForIdle()
        state = QueryState(exact = kettle, asked = "173")
        screen.waitForIdle()
        assertEquals(listOf("open ${kettle.slug}"), done)
    }

    @Test
    fun `rows between lines tint as one rectangle, to their corners`() {
        field.setTextAndPlaceCursorAtEnd("")
        var state by mutableStateOf(QueryState(last = listOf("plague")))
        screen.setContent {
            RedactedTheme { CompositionLocalProvider(LocalIndication provides SolidPress) { QueryPage(state, field, actions) } }
        }
        assertEquals("corner, middle", true to true, screen.pressReaches(screen.onNodeWithText("plague")))
        field.setTextAndPlaceCursorAtEnd("lamp")
        state = QueryState(files = listOf(lamp), asked = "lamp")
        screen.waitForIdle()
        assertEquals("corner, middle", true to true, screen.pressReaches(screen.onNodeWithContentDescription("SCP-017", substring = true)))
    }

    @Test
    fun `a row's tint reaches the edges of the screen, so what it holds has room on both sides`() {
        field.setTextAndPlaceCursorAtEnd("")
        var state by mutableStateOf(QueryState(last = listOf("plague")))
        screen.setContent { RedactedTheme { QueryPage(state, field, actions) } }
        val all = screen.onRoot().getBoundsInRoot()
        fun assertWhole(row: SemanticsNodeInteraction) = row.getBoundsInRoot().run {
            assertEquals("left, right", all.left.value to all.right.value, left.value to right.value)
        }
        assertWhole(screen.onNodeWithText("plague"))
        // The words stay where they were, in line with the heading's.
        val words = screen.onNodeWithText("plague", useUnmergedTree = true).getBoundsInRoot()
        assertEquals(24f + 24f + 14f, words.left.value, 1f)
        field.setTextAndPlaceCursorAtEnd("lamp")
        state = QueryState(files = listOf(lamp), asked = "lamp")
        screen.waitForIdle()
        assertWhole(screen.onNodeWithContentDescription("SCP-017", substring = true))
    }
}
