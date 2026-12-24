package app.redacted.reader.reader

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.IntSize
import app.redacted.reader.ScreenTest
import app.redacted.reader.model.ReaderSettings
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.annotation.Config

/** A window that comes in the middle of a turn can stay hidden on Android 15, and the app then answers no key. */
@Config(application = Application::class, sdk = [35])
class SheetTurnTest : ScreenTest() {
    private var height by mutableStateOf(UPRIGHT)

    private fun open() {
        screen.setContent {
            val window = object : WindowInfo {
                override val isWindowFocused = true
                override val containerSize = IntSize(1000, height)
            }
            CompositionLocalProvider(LocalWindowInfo provides window) {
                ReadingSheet(SheetTab.LIGHT, {}, emptyList(), null, {}, ReaderSettings()) {}
            }
        }
        screen.waitForIdle()
        screen.mainClock.autoAdvance = false
    }

    private fun turn(to: Int, wait: Long) {
        screen.runOnUiThread { height = to }
        pass(wait)
    }

    /** In short steps: what one step changes is drawn with the next. */
    private fun pass(time: Long) = repeat((time / STEP).toInt()) {
        screen.mainClock.advanceTimeBy(STEP)
        screen.waitForIdle()
    }

    private fun windows() = screen.onAllNodes(isDialog()).fetchSemanticsNodes().size

    @Test
    fun `the panel comes at once when it is opened`() {
        open()
        assertEquals(1, windows())
    }

    @Test
    fun `turned, the panel at the side waits until the turn is over`() {
        open()
        turn(SIDEWAYS, wait = 300)
        assertEquals(0, windows())
        pass(400)
        assertEquals(1, windows())
        screen.onNodeWithTag("side-panel").assertExists()
    }

    @Test
    fun `turned and straight back, nothing comes before the second turn is over`() {
        open()
        turn(SIDEWAYS, wait = 200)
        turn(UPRIGHT, wait = 300)
        assertEquals(0, windows())
        pass(400)
        assertEquals(1, windows())
    }

    private companion object {
        const val STEP = 50L
        const val UPRIGHT = 2000
        const val SIDEWAYS = 300
    }
}
