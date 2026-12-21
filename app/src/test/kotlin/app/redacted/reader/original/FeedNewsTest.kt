package app.redacted.reader.original

import app.redacted.reader.room.Deck
import app.redacted.reader.room.Feed
import app.redacted.reader.room.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What a feed's small page answers when asked for news, and what the deck makes of it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FeedNewsTest {
    private val deck = Deck(
        object : Player {
            override fun play() = Unit
            override fun pause() = Unit
            override fun seekTo(ms: Long) = Unit
            override fun reload() = Unit
        },
    )

    @Test
    fun `a page that isn't there yet says nothing`() {
        hear(deck, "null")
        hear(deck, "")
        assertEquals(Feed.LOADING, deck.feed)
    }

    @Test
    fun `ready, then how far it is`() {
        hear(deck, """{"len":60.5,"at":0,"events":["ready"]}""")
        assertEquals(Feed.PLAYING, deck.feed)
        hear(deck, """{"len":60.5,"at":5.2,"events":[]}""")
        assertEquals(5_200L, deck.position)
        assertEquals(60_500L, deck.length)
    }

    @Test
    fun `the end, and a feed lost or refused`() {
        hear(deck, """{"len":60,"at":60,"events":["ready","ended"]}""")
        assertEquals(Feed.ENDED, deck.feed)
        hear(deck, """{"len":60,"at":0,"events":["refused"]}""")
        assertEquals(Feed.LOST, deck.feed)
        assertFalse(deck.canPlayHere)
    }
}
