package app.redacted.reader.reader

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.redacted.reader.room.Deck
import app.redacted.reader.room.Feed
import app.redacted.reader.room.Player
import kotlinx.coroutines.delay

/** How often the time line follows a playing sound. */
private const val STEP_MS = 250L

/** Plays the sound at [url] with the phone's own player, and tells its [deck] how far it is. */
internal class SoundPlayer(private val url: String) : Player {
    private val media = MediaPlayer()
    val deck = Deck(this)

    /** Whether the app is away from the screen, where nothing may start to play. */
    var isAway = false
        set(value) {
            field = value
            if (value) pauseIfPlaying()
        }

    fun open() {
        try {
            media.setAudioAttributes(
                AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).setUsage(AudioAttributes.USAGE_MEDIA).build(),
            )
            media.setOnPreparedListener {
                deck.ready(length())
                if (isAway) pauseIfPlaying()
            }
            media.setOnCompletionListener { deck.ended() }
            media.setOnErrorListener { _, _, _ ->
                deck.lost(canPlayHere = true)
                true
            }
            media.setDataSource(url)
            media.prepareAsync()
        } catch (_: Exception) {
            deck.lost(canPlayHere = true)
        }
    }

    override fun play() = media.start()

    override fun pause() = media.pause()

    override fun seekTo(ms: Long) = media.seekTo(ms.toInt())

    override fun reload() {
        media.reset()
        open()
    }

    fun tellProgress() = deck.progress(media.currentPosition.toLong(), length())

    fun release() = media.release()

    /** 0 when the sound doesn't tell. */
    private fun length() = media.duration.coerceAtLeast(0).toLong()

    private fun pauseIfPlaying() {
        if (deck.feed == Feed.PLAYING) deck.toggle()
    }
}

/** The deck of the sound at [url], which plays as soon as it is there and stops with the screen it is on. */
@Composable
internal fun rememberSoundDeck(url: String): Deck {
    val player = remember(url) { SoundPlayer(url) }
    DisposableEffect(player) {
        player.open()
        onDispose(player::release)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { player.isAway = true }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { player.isAway = false }
    val isPlaying = player.deck.feed == Feed.PLAYING
    LaunchedEffect(player, isPlaying) {
        while (isPlaying) {
            player.tellProgress()
            delay(STEP_MS)
        }
    }
    return player.deck
}
