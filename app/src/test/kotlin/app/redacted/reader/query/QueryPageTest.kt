package app.redacted.reader.query

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import app.redacted.reader.ScreenTest
import app.redacted.reader.archive.StackFile
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.ObjectClass
import org.junit.Assert.assertEquals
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
        assertEquals(listOf("forget 17", "forget all"), done)
        screen.onNodeWithText("plague").performClick()
        assertEquals("plague", field.text.toString())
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
        assertEquals(listOf("open scp-1700", "open scp-017"), done)
    }

    @Test
    fun `Go opens the first title`() {
        page(QueryState(files = listOf(kettle, lamp)), "kettle")
        go()
        assertEquals(listOf("open scp-1700"), done)
    }

    @Test
    fun `Go waits for the file of the last letter typed`() {
        var state by mutableStateOf(QueryState(exact = lamp, asked = "17"))
        screen.setContent { RedactedTheme { QueryPage(state, TextFieldState("1700"), actions) } }
        go()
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
        assertEquals(emptyList<String>(), done)
    }

    @Test
    fun `without the wiki's lists only numbers are found`() {
        page(QueryState(hasTitles = false), "lamp")
        screen.onNodeWithText("TITLES NOT ON FILE").assertExists()
        screen.onAllNodesWithText("NO FILE ON RECORD").assertCountEquals(0)
    }

    @Test
    fun `an unassigned number isn't opened by Go`() {
        page(QueryState(exact = lamp.copy(written = false)), "17")
        screen.onNodeWithContentDescription("SCP-017, Unassigned").assertExists()
        go()
        assertEquals(emptyList<String>(), done)
    }
}
