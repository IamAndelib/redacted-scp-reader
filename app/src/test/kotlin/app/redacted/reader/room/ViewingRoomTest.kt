package app.redacted.reader.room

import android.content.pm.ActivityInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.designsystem.viewerAccent
import app.redacted.reader.model.Scheme
import app.redacted.reader.reader.BarIcons
import app.redacted.reader.reader.LocalBarIcons
import app.redacted.reader.reader.brightest
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

@OptIn(ExperimentalRoborazziApi::class)
class ViewingRoomTest : ScreenTest() {
    private val asked = mutableListOf<String>()
    private val deck = Deck(
        object : Player {
            override fun play() {
                asked += "play"
            }
            override fun pause() {
                asked += "pause"
            }
            override fun seekTo(ms: Long) {
                asked += "seek $ms"
            }
            override fun reload() {
                asked += "reload"
            }
        },
    )
    private val bars = BarIcons()
    private var closed = 0
    private var originals = 0

    /** Where the phone's clock stands when the test begins: a phone that has been on a while is far from zero. */
    private var since = 0L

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
                        clock = { since + screen.mainClock.currentTime },
                    )
                }
            }
        }
        if (ready) {
            act {
                deck.ready(60_000)
                deck.progress(5_000, 60_000)
                deck.touched(screen.mainClock.currentTime)
            }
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
        screen.onNodeWithContentDescription("Close").assertDoesNotExist()
        screen.onNodeWithTag("room-bar").performTouchInput { click(Offset(24.dp.toPx(), height / 2f)) }
        screen.mainClock.advanceTimeBy(600)
        assertEquals("a hidden ✕ doesn't close the room", 0, closed)
        screen.onNodeWithContentDescription("Pause").assertIsDisplayed()
        screen.mainClock.advanceTimeBy(4_000)
        screen.onNodeWithTag("room").performTouchInput { click(center) }
        screen.mainClock.advanceTimeBy(600)
        screen.onNodeWithContentDescription("Pause").assertIsDisplayed()
    }

    @Test
    fun `the controls show when the recording starts, on a phone that has been on for an hour`() {
        since = 3_600_000
        room(ready = false)
        act { deck.ready(60_000) }
        screen.onNodeWithContentDescription("Pause").assertIsDisplayed()
    }

    @Test
    fun `with the controls hidden, TalkBack can call them back`() {
        room()
        screen.mainClock.advanceTimeBy(4_000)
        screen.onNodeWithContentDescription("Pause").assertDoesNotExist()
        screen.onNodeWithTag("room").performSemanticsAction(SemanticsActions.OnClick)
        screen.mainClock.advanceTimeBy(600)
        screen.onNodeWithContentDescription("Pause").assertIsDisplayed()
    }

    @Test
    fun `a tap while the controls show hides them at once, as a second tap on a player does`() {
        room()
        screen.onNodeWithContentDescription("Pause").assertIsDisplayed()
        screen.onNodeWithTag("room").performTouchInput { click(center) }
        // The tap counts once no second one follows (300 ms); the controls then fade out.
        screen.mainClock.advanceTimeBy(1_200)
        screen.onNodeWithContentDescription("Pause").assertDoesNotExist()
        screen.onNodeWithTag("room").performTouchInput { click(center) }
        screen.mainClock.advanceTimeBy(600)
        screen.onNodeWithContentDescription("Pause").assertIsDisplayed()
    }

    @Test
    fun `paused, a tap leaves the controls where they are`() {
        room()
        screen.onNodeWithContentDescription("Pause").performClick()
        screen.mainClock.advanceTimeBy(600)
        screen.onNodeWithTag("room").performTouchInput { click(center) }
        screen.mainClock.advanceTimeBy(600)
        screen.onNodeWithContentDescription("Play").assertIsDisplayed()
    }

    @Test
    fun `the room opens the way the phone is held, and only its mark turns it, until it is closed`() {
        var there by mutableStateOf(true)
        deck.ready(60_000)
        screen.setContent { RedactedTheme { if (there) ViewingRoom("EXTERNAL FEED", "SCP-0000", deck, { Box(it) }, {}, {}) } }
        screen.waitForIdle()
        // Nothing is asked for: the screen stays as it is, and follows the phone.
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, screen.activity.requestedOrientation)
        screen.onNodeWithContentDescription("Turn sideways").performClick()
        screen.mainClock.advanceTimeBy(600)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, screen.activity.requestedOrientation)
        screen.onNodeWithContentDescription("Turn upright").performClick()
        screen.mainClock.advanceTimeBy(600)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, screen.activity.requestedOrientation)
        screen.runOnUiThread { there = false }
        screen.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, screen.activity.requestedOrientation)
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp-land")
    fun `opened with the phone held sideways, the room stays so, and its mark sets it upright`() {
        room()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, screen.activity.requestedOrientation)
        screen.onNodeWithContentDescription("Turn upright").performClick()
        screen.mainClock.advanceTimeBy(600)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, screen.activity.requestedOrientation)
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp")
    fun `a tablet has no turn mark`() {
        room()
        screen.onNodeWithContentDescription("Turn upright").assertDoesNotExist()
        screen.onNodeWithContentDescription("Turn sideways").assertDoesNotExist()
    }

    @Test
    fun `the play button and the time line take the accent of the reader's look, also in light mode`() {
        var accent = Color.Unspecified
        var darkSide = Color.Unspecified
        screen.mainClock.autoAdvance = false
        screen.setContent {
            RedactedTheme(Scheme.MEMETIC, dark = true) { darkSide = MaterialTheme.colorScheme.primary }
            RedactedTheme(Scheme.MEMETIC, dark = false) {
                accent = viewerAccent()
                ViewingRoom("EXTERNAL FEED", "SCP-0000", deck, {
                    Box(it.fillMaxSize().background(Color.DarkGray))
                }, {}, {}, clock = { screen.mainClock.currentTime })
            }
        }
        act {
            deck.ready(60_000)
            deck.progress(30_000, 60_000)
            deck.touched(screen.mainClock.currentTime)
        }
        val picture = screen.onRoot().captureToImage().asAndroidBitmap()
        val play = screen.onNodeWithContentDescription("Pause").getBoundsInRoot()
        val at = with(screen.density) { Offset(play.left.toPx() + 10.dp.toPx(), ((play.top + play.bottom) / 2).toPx()) }
        assertEquals("the play button's disc", accent.toArgb(), picture.getPixel(at.x.toInt(), at.y.toInt()))
        assertEquals("the accent of the look's dark side, readable on black", darkSide, accent)
    }

    @Test
    fun `the skip buttons stand apart from the play button`() {
        room()
        val back = screen.onNodeWithContentDescription("Back 10 seconds").getBoundsInRoot()
        val play = screen.onNodeWithContentDescription("Pause").getBoundsInRoot()
        val on = screen.onNodeWithContentDescription("On 10 seconds").getBoundsInRoot()
        assertTrue("back $back, play $play", play.left - back.right >= 20.dp)
        assertTrue("play $play, on $on", on.left - play.right >= 20.dp)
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
        screen.mainClock.advanceTimeBy(TOUCH_SEEN)
        assertEquals(listOf("seek 0", "play"), asked)
        act { deck.ended() }
        screen.onNodeWithText("Return to file").performClick()
        screen.mainClock.advanceTimeBy(TOUCH_SEEN)
        assertEquals(1, closed)
    }

    @Test
    fun `tried again, FEED LOST stays until there is an answer, and LINKING comes when that takes long`() {
        room()
        act { deck.lost(canPlayHere = false) }
        screen.onNodeWithText("Retry").performClick()
        screen.mainClock.advanceTimeBy(TOUCH_SEEN + 100)
        screen.onNodeWithText("FEED LOST").assertIsDisplayed()
        screen.onNodeWithText("Open the wiki's page").assertIsDisplayed()
        screen.onNodeWithText("LINKING").assertDoesNotExist()
        screen.mainClock.advanceTimeBy(300)
        screen.onNodeWithText("FEED LOST").assertDoesNotExist()
        screen.onNodeWithText("LINKING").assertIsDisplayed()
    }

    @Test
    fun `a lost feed can be tried again, and one that can't play here offers the wiki's page`() {
        room()
        act { deck.lost(canPlayHere = false) }
        screen.onNodeWithText("FEED LOST").assertIsDisplayed()
        screen.onNodeWithText("Open the wiki's page").performClick()
        screen.mainClock.advanceTimeBy(TOUCH_SEEN)
        assertEquals(1, originals)
        screen.onNodeWithText("Retry").performClick()
        screen.mainClock.advanceTimeBy(TOUCH_SEEN)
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

    private companion object {
        /** A button acts a moment after its touch. */
        const val TOUCH_SEEN = 200L
    }
}
