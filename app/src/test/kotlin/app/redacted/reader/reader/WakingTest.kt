package app.redacted.reader.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import app.redacted.reader.ScreenTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WakingTest : ScreenTest() {
    private val restored = StateRestorationTester(screen)

    private fun high() = screen.onNodeWithTag("shown").getBoundsInRoot().height.value

    @Test
    fun `it opens from a line, once, and not again when the phone is turned`() {
        screen.mainClock.autoAdvance = false
        restored.setContent { Waking { Box(Modifier.fillMaxWidth().height(200.dp).testTag("shown")) } }
        screen.mainClock.advanceTimeBy(100)
        assertTrue("a line at first, not ${high()}", high() < 10f)
        screen.mainClock.advanceTimeBy(1000)
        assertEquals(200f, high(), 1f)
        restored.emulateSavedInstanceStateRestore()
        assertEquals("shown at once", 200f, high(), 1f)
    }
}
