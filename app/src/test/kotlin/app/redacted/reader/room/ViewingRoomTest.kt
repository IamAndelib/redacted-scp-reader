package app.redacted.reader.room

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

    private fun room(canTurn: Boolean = false, ready: Boolean = true, withStill: Boolean = true) {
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
                    canTurn = canTurn,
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
    fun `with rotation locked, the turn mark draws the recording sideways`() {
        room(canTurn = true)
        val upright = screen.onNodeWithTag("stage").getBoundsInRoot()
        assertTrue(upright.right - upright.left > upright.bottom - upright.top)
        screen.onNodeWithContentDescription("Show it sideways").performClick()
        screen.mainClock.advanceTimeBy(600)
        val turned = screen.onNodeWithTag("stage").getBoundsInRoot()
        assertTrue("$turned", turned.bottom - turned.top > turned.right - turned.left)
        screen.onNodeWithContentDescription("Show it upright").assertExists()
    }

    @Test
    fun `without rotation locked there is no turn mark, the phone turns the room itself`() {
        room(canTurn = false)
        screen.onNodeWithContentDescription("Show it sideways").assertDoesNotExist()
    }

    @Test
    fun `the phone's own icons turn light over the black room, even in a light theme`() {
        room()
        assertEquals(false, bars.onLight)
    }

    @Test
    fun pictures() {
        room(canTurn = true)
        record("room-playing")
        screen.onNodeWithTag("room").performTouchInput { doubleClick(Offset(width * 0.15f, centerY)) }
        screen.mainClock.advanceTimeBy(400)
        record("room-jump")
        act { deck.ended() }
        record("room-ended")
        act { deck.lost(canPlayHere = false) }
        record("room-lost")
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
