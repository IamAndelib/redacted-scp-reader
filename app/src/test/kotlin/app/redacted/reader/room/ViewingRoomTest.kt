package app.redacted.reader.room

import androidx.compose.ui.unit.dp

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import org.robolectric.annotation.Config
import android.content.pm.ActivityInfo
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.geometry.Offset
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import org.junit.Assert.assertEquals
import androidx.compose.runtime.CompositionLocalProvider
import app.redacted.reader.reader.BarIcons
import app.redacted.reader.reader.LocalBarIcons
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertTrue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.asAndroidBitmap
import app.redacted.reader.reader.brightest
import org.junit.Test

@OptIn(ExperimentalRoborazziApi::class)
class ViewingRoomTest : ScreenTest() {
    private val asked = mutableListOf<String>()
    private val deck = Deck(
        object : Player {
            override fun play() { asked += "play" }
            override fun pause() { asked += "pause" }
            override fun seekTo(ms: Long) { asked += "seek $ms" }
            override fun reload() { asked += "reload" }
        },
    )
    private val bars = BarIcons()
    private var closed = 0
    private var originals = 0

    private fun room(ready: Boolean = true, withStill: Boolean = true) {
        screen.mainClock.autoAdvance = false
        screen.setContent {
            RedactedTheme(dark = false) {
                CompositionLocalProvider(LocalBarIcons provides bars) {
                ViewingRoom(
                    kind = "EXTERNAL FEED",
                    name = "SCP-0000 · YOUTUBE",
                    deck = deck,
                    stage = { Box(it.fillMaxSize().background(Color.DarkGray).testTag("stage")) },
                    still = if (withStill) ({ Box(it.fillMaxSize().background(Color.Gray).testTag("still")) }) else null,
                    onOriginal = { originals++ },
                    onClose = { closed++ },
                    clock = { screen.mainClock.currentTime },
                )
                }
            }
        }
        if (ready) act {
            deck.ready(60_000)
            deck.progress(5_000, 60_000)
            deck.touched(screen.mainClock.currentTime)
        }
        asked.clear()
    }

    /** What the player tells the deck reaches the screen at its next frame. */
    private fun act(change: () -> Unit) {
        change()
        Snapshot.sendApplyNotifications()
        screen.mainClock.advanceTimeBy(600)
    }

    @Test
    fun `the controls fade after three seconds, and a tap brings them back`() {
        room()
        screen.onNodeWithContentDescription("Pause").assertIsDisplayed()
        screen.mainClock.advanceTimeBy(4_000)
        screen.onNodeWithContentDescription("Pause").assertDoesNotExist()
        screen.onNodeWithContentDescription("Close").performClick()
        screen.mainClock.advanceTimeBy(600)
        assertEquals("a hidden ✕ doesn't close the room", 0, closed)
        screen.onNodeWithContentDescription("Pause").assertIsDisplayed()
        screen.mainClock.advanceTimeBy(4_000)
        screen.onNodeWithTag("room").performTouchInput { click(center) }
        screen.mainClock.advanceTimeBy(600)
        screen.onNodeWithContentDescription("Pause").assertIsDisplayed()
    }

    @Test
    fun `a double tap on the right goes ten seconds on, on the left ten back`() {
        room()
        screen.onNodeWithTag("room").performTouchInput { doubleClick(Offset(width * 0.85f, centerY)) }
        screen.mainClock.advanceTimeBy(600)
        screen.onNodeWithTag("room").performTouchInput { doubleClick(Offset(width * 0.15f, centerY)) }
        screen.mainClock.advanceTimeBy(600)
        assertEquals(listOf("seek 15000", "seek 5000"), asked)
    }

    @Test
    fun `the picture sits in the middle of the screen, and stays there as the controls come and go`() {
        room()
        val screenBox = screen.onNodeWithTag("room").getBoundsInRoot()
        val middle = (screenBox.top + screenBox.bottom) / 2
        val shown = screen.onNodeWithTag("monitor").getBoundsInRoot()
        assertEquals(middle.value, ((shown.top + shown.bottom) / 2).value, 1f)
        screen.mainClock.advanceTimeBy(4_000)
        screen.onNodeWithContentDescription("Pause").assertDoesNotExist()
        assertEquals(shown, screen.onNodeWithTag("monitor").getBoundsInRoot())
    }

    @Test
    fun `a double tap shows its jump beside the time code for a moment, adding up when repeated`() {
        room()
        screen.onNodeWithTag("room").performTouchInput { doubleClick(Offset(width * 0.85f, centerY)) }
        screen.mainClock.advanceTimeBy(400)
        screen.onNodeWithText("+10").assertIsDisplayed()
        screen.onNodeWithTag("room").performTouchInput { doubleClick(Offset(width * 0.85f, centerY)) }
        screen.mainClock.advanceTimeBy(400)
        screen.onNodeWithText("+20").assertIsDisplayed()
        screen.mainClock.advanceTimeBy(1_500)
        screen.onNodeWithText("+20").assertDoesNotExist()
        screen.onNodeWithTag("room").performTouchInput { doubleClick(Offset(width * 0.15f, centerY)) }
        screen.mainClock.advanceTimeBy(400)
        screen.onNodeWithText("\u221210").assertIsDisplayed()
    }

    @Test
    fun `the end of a recording offers a replay and the way back to the file`() {
        room()
        act { deck.ended() }
        screen.onNodeWithText("END OF RECORDING").assertIsDisplayed()
        screen.onNodeWithText("Replay").performClick()
        assertEquals(listOf("seek 0", "play"), asked)
        act { deck.ended() }
        screen.onNodeWithText("Return to file").performClick()
        assertEquals(1, closed)
    }

    @Test
    fun `a lost feed can be tried again, and one that can't play here offers the wiki's page`() {
        room()
        act { deck.lost(canPlayHere = false) }
        screen.onNodeWithText("FEED LOST").assertIsDisplayed()
        screen.onNodeWithText("Open the wiki's page").performClick()
        assertEquals(1, originals)
        screen.onNodeWithText("Retry").performClick()
        assertEquals(listOf("reload"), asked)
    }

    @Test
    fun `the feed loads at once, its still with LINKING and a running line until the first frame`() {
        room(ready = false)
        screen.onNodeWithTag("stage").assertExists()
        screen.onNodeWithTag("still").assertIsDisplayed()
        screen.onNodeWithText("LINKING").assertIsDisplayed()
        screen.onNodeWithTag("running-line").assertExists()
        screen.onNodeWithText("Play").assertDoesNotExist()
        act { deck.ready(60_000) }
        screen.onNodeWithTag("still").assertDoesNotExist()
        screen.onNodeWithText("LINKING").assertDoesNotExist()
        screen.onNodeWithTag("running-line").assertDoesNotExist()
    }

    @Test
    fun `the room turns the window to landscape on a phone while it is open, and back when it closes`() {
        var there by mutableStateOf(true)
        screen.setContent { RedactedTheme { if (there) ViewingRoom("EXTERNAL FEED", "SCP-0000", deck, { Box(it) }, {}, {}) } }
        screen.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, screen.activity.requestedOrientation)
        screen.runOnUiThread { there = false }
        screen.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, screen.activity.requestedOrientation)
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp")
    fun `on a tablet the room keeps the window's way up`() {
        room()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, screen.activity.requestedOrientation)
    }

    @Test
    fun `the phone's own icons turn light over the black room, even in a light theme`() {
        room()
        assertEquals(false, bars.onLight)
    }

    @Test
    fun pictures() {
        room()
        record("room-playing")
        screen.onNodeWithTag("room").performTouchInput { doubleClick(Offset(width * 0.15f, centerY)) }
        screen.mainClock.advanceTimeBy(400)
        record("room-jump")
        act { deck.ended() }
        record("room-ended")
        act { deck.lost(canPlayHere = false) }
        record("room-lost")
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xhdpi")
    fun `held sideways, LINKING sits below the bar too`() {
        room(ready = false)
        screen.mainClock.advanceTimeBy(1_000)
        val bar = screen.onNodeWithTag("room-bar").getBoundsInRoot()
        val linking = screen.onNodeWithText("LINKING").getBoundsInRoot()
        assertTrue("under the bar: $linking, bar $bar", linking.top >= bar.bottom)
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xhdpi")
    fun `held sideways, the time code moves below the bar while it shows, and back to the corner after`() {
        room()
        val bar = screen.onNodeWithTag("room-bar").getBoundsInRoot()
        val monitor = screen.onNodeWithTag("monitor").getBoundsInRoot()
        assertTrue("the bar lies over the picture here: $bar, $monitor", bar.bottom > monitor.top)
        val shown = screen.onNodeWithTag("time-code", useUnmergedTree = true).getBoundsInRoot()
        assertTrue("under the bar: $shown, bar $bar", shown.top >= bar.bottom)
        screen.mainClock.advanceTimeBy(4_000)
        val hidden = screen.onNodeWithTag("time-code", useUnmergedTree = true).getBoundsInRoot()
        assertEquals((monitor.top + 10.dp).value, hidden.top.value, 1f)
    }

    /** Held sideways, as the room turns a phone: the bar and the deck over the picture's edges. */
    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xhdpi")
    fun picturesLandscape() {
        room()
        record("room-landscape")
    }

    private fun record(name: String) = captureScreenRoboImage("${System.getProperty("screenshots")}/$name.png")

    @Test
    fun `a swipe down leaves the room open`() {
        room()
        screen.onNodeWithTag("room").performTouchInput { swipeDown() }
        screen.mainClock.advanceTimeBy(600)
        assertEquals(0, closed)
    }

    @Test
    fun `a feed without a still loads with the bars, light on the black`() {
        room(ready = false, withStill = false)
        screen.mainClock.advanceTimeBy(400)
        screen.onNodeWithText("DECLASSIFYING…").assertExists()
        val seen = screen.onNodeWithTag("monitor").captureToImage().asAndroidBitmap()
        assertTrue("the bars should be light on black, brightest ${brightest(seen)}", brightest(seen) > 0.6f)
    }
}
