package app.redacted.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Test

class AfterTouchTest : ScreenTest() {
    @Test
    fun `the touch is seen before anything happens, and two quick taps are one`() {
        var done = 0
        screen.setContent { Box(Modifier.testTag("place").size(48.dp).clickable(onClick = afterTouch { done++ })) }
        screen.mainClock.autoAdvance = false
        repeat(2) { screen.onNodeWithTag("place").performClick() }
        screen.mainClock.advanceTimeBy(64)
        assertEquals("while it lights up", 0, done)
        screen.mainClock.advanceTimeBy(160)
        assertEquals(1, done)
        screen.onNodeWithTag("place").performClick()
        screen.mainClock.advanceTimeBy(200)
        assertEquals("the next tap counts again", 2, done)
    }

    @Test
    fun `a place that leaves the screen before its action still answers when it is back`() {
        var done = 0
        val list = LazyListState()
        lateinit var scope: CoroutineScope
        screen.setContent {
            scope = rememberCoroutineScope()
            LazyColumn(Modifier.size(200.dp), list) {
                items(40) { Box(Modifier.testTag("place $it").size(48.dp).clickable(onClick = afterTouch { done++ })) }
            }
        }
        screen.mainClock.autoAdvance = false
        screen.onNodeWithTag("place 0").performClick()
        screen.runOnUiThread { scope.launch { list.scrollToItem(20) } }
        screen.mainClock.advanceTimeBy(300)
        screen.runOnUiThread { scope.launch { list.scrollToItem(0) } }
        screen.mainClock.advanceTimeBy(300)
        val before = done
        // Whichever of them got the place that was kept.
        repeat(4) {
            screen.onNodeWithTag("place $it").performClick()
            screen.mainClock.advanceTimeBy(300)
        }
        assertEquals(before + 4, done)
    }
}
