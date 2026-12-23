package app.redacted.reader.room

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The line of a recording is moved by dragging its handle, by a tap, or by a screen reader. */
class TimeLineTest : ScreenTest() {
    private val asked = mutableListOf<Long>()
    private val deck = Deck(object : Player {
        override fun play() = Unit

        override fun pause() = Unit

        override fun seekTo(ms: Long) {
            asked += ms
        }

        override fun reload() = Unit
    })

    private fun line() = screen.run {
        setContent { TimeLine(deck, Color.Blue, Color.Gray, Modifier.width(300.dp)) }
        onNodeWithContentDescription("Time line")
    }

    @Test
    fun `dragged, the time follows the finger, and the player is asked once, at the end`() {
        deck.ready(60_000)
        line().performTouchInput { swipe(percentOffset(0.05f, 0.5f), center, durationMillis = 300) }
        screen.waitForIdle()
        assertEquals("asked $asked", 1, asked.size)
        assertTrue("asked $asked", asked.single() in 24_000L..33_000L)
        assertEquals(asked.single(), deck.position)
    }

    @Test
    fun `a tap goes there`() {
        deck.ready(60_000)
        line().performTouchInput { click(center) }
        screen.waitForIdle()
        assertTrue("asked $asked", asked.single() in 27_000L..33_000L)
    }

    @Test
    fun `a screen reader moves it too`() {
        deck.ready(60_000)
        line().performSemanticsAction(SemanticsActions.SetProgress) { it(0.5f) }
        screen.waitForIdle()
        assertEquals(listOf(30_000L), asked)
    }

    @Test
    fun `a recording that doesn't tell its length stays where it is`() {
        deck.ready(0)
        line().performTouchInput { click(center) }
        screen.waitForIdle()
        assertEquals(emptyList<Long>(), asked)
    }
}
