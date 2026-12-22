package app.redacted.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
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
}
