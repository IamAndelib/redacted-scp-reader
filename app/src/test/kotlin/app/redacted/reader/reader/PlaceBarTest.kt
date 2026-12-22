package app.redacted.reader.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceBarTest : ScreenTest() {
    @Test
    fun `the place bar has a hairline above it and reaches the bottom of the page`() {
        screen.setContent {
            RedactedTheme { Box(Modifier.fillMaxSize().testTag("screen"), Alignment.BottomCenter) { PlaceBar("Description", 3) {} } }
        }
        val line = screen.onNodeWithTag("place-line", useUnmergedTree = true).getBoundsInRoot()
        val words = screen.onNodeWithText("Description").getBoundsInRoot()
        val bottom = screen.onNodeWithTag("screen").getBoundsInRoot().bottom
        val bar = screen.onNodeWithTag("place-bar").getBoundsInRoot()
        assertTrue("the line at ${line.top}, the bar at ${bar.top}", line.top == bar.top && line.bottom - line.top <= 1.dp)
        assertTrue("words at ${words.top}, bar at ${bar.top}", words.top - bar.top >= 10.dp)
        assertTrue("bar ends at ${bar.bottom}, screen at $bottom", bar.bottom == bottom)
    }
}
