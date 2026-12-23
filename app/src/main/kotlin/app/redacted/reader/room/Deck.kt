package app.redacted.reader.room

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What a recording's player is asked to do. It answers through the [Deck]'s ready, progress, ended and lost. */
internal interface Player {
    fun play()
    fun pause()
    fun seekTo(ms: Long)

    /** Starts over after the feed was lost. */
    fun reload()
}

/** Where a recording is. */
internal enum class Feed { LOADING, PLAYING, PAUSED, ENDED, LOST }

/** How far a skip goes. */
internal const val SKIP_MS = 10_000L

/** How long the controls stay after the last touch while the recording plays. */
private const val FADE_MS = 3_000L

/**
 * The deck under a recording, whatever plays it: it keeps where the recording is and what the controls show, and asks
 * the [player] to play, pause and seek. The player tells it how far it is.
 */
internal class Deck(private val player: Player) {
    var feed by mutableStateOf(Feed.LOADING)
        private set
    var position by mutableLongStateOf(0L)
        private set
    var length by mutableLongStateOf(0L)
        private set

    /** False when the feed's owner doesn't let it play in apps: the wiki's page is offered instead. */
    var canPlayHere by mutableStateOf(true)
        private set
    private var lastTouch by mutableLongStateOf(0L)

    /** Whether a finger holds the time line: the position is then where the finger is. */
    private var held = false

    /** The player has the recording, [length] long: it plays at once. */
    fun ready(length: Long) {
        this.length = length
        feed = Feed.PLAYING
        player.play()
    }

    fun progress(position: Long, length: Long) {
        if (!held) this.position = position
        if (length > 0) this.length = length
    }

    fun toggle() = when (feed) {
        Feed.PLAYING -> {
            feed = Feed.PAUSED
            player.pause()
        }

        Feed.PAUSED -> {
            feed = Feed.PLAYING
            player.play()
        }

        else -> Unit
    }

    /** Ten seconds on or back, never past either end. */
    fun skip(forward: Boolean) {
        if (feed != Feed.PLAYING && feed != Feed.PAUSED) return
        seekTo(position + if (forward) SKIP_MS else -SKIP_MS)
    }

    /** The finger on the time line has come to [ms]. The player is asked only once it lets go: a slow server can't follow a finger. */
    fun hold(ms: Long) {
        if (feed == Feed.LOADING || feed == Feed.LOST) return
        held = true
        position = within(ms)
    }

    /** The finger let go. Pulled back from its end, a recording waits there to be played. */
    fun letGo() {
        if (!held) return
        held = false
        if (feed == Feed.ENDED) feed = Feed.PAUSED
        seekTo(position)
    }

    private fun seekTo(ms: Long) {
        position = within(ms)
        player.seekTo(position)
    }

    private fun within(ms: Long) = ms.coerceIn(0L, length.coerceAtLeast(0L))

    fun ended() {
        held = false
        feed = Feed.ENDED
        position = length
    }

    fun replay() {
        if (feed != Feed.ENDED) return
        position = 0
        player.seekTo(0)
        feed = Feed.PLAYING
        player.play()
    }

    fun lost(canPlayHere: Boolean) {
        held = false
        feed = Feed.LOST
        this.canPlayHere = canPlayHere
    }

    fun retry() {
        if (feed != Feed.LOST) return
        feed = Feed.LOADING
        player.reload()
    }

    fun touched(now: Long) {
        lastTouch = now
    }

    /** A tap on the picture: it hides the controls while they show over a playing recording, and else brings them. */
    fun tapped(now: Long) {
        lastTouch = if (feed == Feed.PLAYING && controlsShown(now)) now - FADE_MS else now
    }

    /** Whether the controls show: always unless the recording plays and was left alone for three seconds. */
    fun controlsShown(now: Long): Boolean = feed != Feed.PLAYING || now - lastTouch < FADE_MS
}
