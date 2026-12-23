package app.redacted.reader.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeButtonsTest : ScreenTest() {
    private val list = LazyListState()
    private val done = mutableListOf<String>()

    private var first by mutableStateOf(50.dp)

    /** Twenty short items and an end higher than the screen. */
    private fun page() = screen.setContent {
        RedactedTheme {
            LazyColumn(Modifier.size(360.dp, 500.dp), list, PaddingValues(bottom = 24.dp)) {
                items(20) { Box(Modifier.fillMaxWidth().height(if (it == 0) first else 50.dp)) }
                item { Box(Modifier.fillMaxWidth().height(900.dp)) }
            }
            Box(Modifier.size(360.dp, 500.dp), Alignment.BottomEnd) {
                EdgeButtons(rememberEdges(list), { done += "top" }, { done += "end" })
            }
        }
    }

    private fun moveBy(dp: Int) {
        screen.runOnUiThread { list.dispatchRawDelta(dp * screen.density.density) }
        screen.waitForIdle()
    }

    private fun shown() = listOf("To the top", "To the end").filter { screen.onAllNodesWithContentDescription(it).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun `near an end of the page there is no button to it`() {
        page()
        assertEquals("at the top", listOf("To the end"), shown())
        moveBy(110)
        assertEquals("a little below it", listOf("To the end"), shown())
        moveBy(30)
        assertEquals("farther down", listOf("To the top", "To the end"), shown())
        // 1900 high, 476 of it on the screen: the end is reached at 1424.
        moveBy(1424 - 140 - 130)
        assertEquals("130 before the end", listOf("To the top", "To the end"), shown())
        moveBy(30)
        assertEquals("a little before the end", listOf("To the top"), shown())
    }

    @Test
    fun `the end is the end of the last item, not its beginning`() {
        page()
        screen.runOnUiThread { runBlocking { list.scrollToItem(20) } }
        screen.waitForIdle()
        assertTrue(list.canScrollForward)
        assertEquals(listOf("To the top", "To the end"), shown())
    }

    @Test
    fun `a page that got lower above still knows how near its top is`() {
        page()
        moveBy(200)
        assertEquals(listOf("To the top", "To the end"), shown())
        moveBy(-200)
        first = 10.dp
        screen.waitForIdle()
        moveBy(125)
        assertEquals("125 below the top, of which the first item gave 10", listOf("To the top", "To the end"), shown())
        moveBy(-10)
        assertEquals("a little below it", listOf("To the end"), shown())
    }

    @Test
    fun `the button left alone has the lowest place`() {
        page()
        fun bottom(said: String) = screen.onNodeWithContentDescription(said).fetchSemanticsNode().boundsInRoot.bottom
        moveBy(400)
        val lowest = bottom("To the end")
        assertTrue(bottom("To the top") < lowest)
        moveBy(5000)
        assertEquals(lowest, bottom("To the top"), 1f)
        screen.onNodeWithContentDescription("To the top").performClick()
        screen.waitForIdle()
        assertEquals(listOf("top"), done)
    }
}
