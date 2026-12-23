package app.redacted.reader.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The deck under a recording: what it shows, and what it asks of the player, whatever the player is. */
class DeckTest {
    private val asked = mutableListOf<String>()
    private val player = object : Player {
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
    }
    private val deck = Deck(player)

    private fun playing(at: Long = 5_000, length: Long = 60_000) {
        deck.ready(length)
        deck.progress(at, length)
        asked.clear()
    }

    @Test
    fun `it loads, then plays by itself`() {
        assertEquals(Feed.LOADING, deck.feed)
        deck.ready(60_000)
        assertEquals(Feed.PLAYING, deck.feed)
        assertEquals(listOf("play"), asked)
    }

    @Test
    fun `the middle button pauses and plays`() {
        playing()
        deck.toggle()
        assertEquals(Feed.PAUSED, deck.feed)
        deck.toggle()
        assertEquals(Feed.PLAYING, deck.feed)
        assertEquals(listOf("pause", "play"), asked)
    }

    @Test
    fun `skips go ten seconds, never past either end`() {
        playing(at = 5_000)
        deck.skip(forward = true)
        deck.skip(forward = false)
        assertEquals(listOf("seek 15000", "seek 5000"), asked)
        asked.clear()
        deck.skip(forward = false)
        deck.skip(forward = false)
        assertEquals(listOf("seek 0", "seek 0"), asked)
        playing(at = 55_000)
        deck.skip(forward = true)
        assertEquals(listOf("seek 60000"), asked)
    }

    @Test
    fun `the end offers a replay from the start`() {
        playing()
        deck.ended()
        assertEquals(Feed.ENDED, deck.feed)
        deck.skip(forward = true)
        deck.toggle()
        assertEquals(emptyList<String>(), asked)
        deck.replay()
        assertEquals(Feed.PLAYING, deck.feed)
        assertEquals(listOf("seek 0", "play"), asked)
    }

    @Test
    fun `a lost feed can be tried again`() {
        playing()
        deck.lost(canPlayHere = true)
        assertEquals(Feed.LOST, deck.feed)
        assertTrue(deck.canPlayHere)
        deck.retry()
        assertEquals(Feed.LOADING, deck.feed)
        assertEquals(listOf("reload"), asked)
    }

    @Test
    fun `a feed that may not play in apps says so`() {
        deck.lost(canPlayHere = false)
        assertFalse(deck.canPlayHere)
    }

    @Test
    fun `times read as on a deck`() {
        assertEquals("00:00", deckTime(0))
        assertEquals("01:05", deckTime(65_400))
        assertEquals("1:02:05", deckTime(3_725_000))
    }

    @Test
    fun `the controls fade three seconds after the last touch while it plays, never while it waits`() {
        playing()
        deck.touched(now = 1_000)
        assertTrue(deck.controlsShown(now = 3_900))
        assertFalse(deck.controlsShown(now = 4_000))
        deck.touched(now = 4_100)
        assertTrue(deck.controlsShown(now = 4_200))
        deck.toggle()
        assertTrue(deck.controlsShown(now = 60_000))
    }

    @Test
    fun `a finger on the line moves the time, and the player follows when it lets go`() {
        val deck = Deck(player).apply { ready(60_000) }
        asked.clear()
        deck.hold(20_000)
        deck.progress(1_000, 60_000)
        deck.hold(90_000)
        assertEquals(60_000L, deck.position)
        assertEquals("nothing while it is held", emptyList<String>(), asked)
        deck.hold(30_000)
        deck.letGo()
        assertEquals(listOf("seek 30000"), asked)
        deck.progress(31_000, 60_000)
        assertEquals(31_000L, deck.position)
    }

    @Test
    fun `pulled back from its end, a recording waits there`() {
        val deck = Deck(player).apply { ready(60_000) }
        deck.ended()
        asked.clear()
        deck.hold(10_000)
        deck.letGo()
        assertEquals(Feed.PAUSED to 10_000L, deck.feed to deck.position)
        assertEquals(listOf("seek 10000"), asked)
    }
}
