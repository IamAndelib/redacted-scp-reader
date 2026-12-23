package app.redacted.reader.reader

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.redacted.reader.room.Deck
import app.redacted.reader.room.Feed
import app.redacted.reader.room.Player
import kotlinx.coroutines.delay

/** How often the time line follows a playing sound. */
private const val STEP_MS = 250L

/** Plays the sound or video at [url] with the phone's own player, and tells its [deck] how far it is. */
internal class FilePlayer(private val url: String) : Player {
    private val media = MediaPlayer()
    val deck = Deck(this)

    /** How wide a video is to its height, once the player knows. */
    var proportions by mutableStateOf<Float?>(null)
        private set

    /** Where a video is drawn: on the page, or in the viewing room over it. */
    var surface: Surface? = null
        set(value) {
            field = value
            media.setSurface(value)
        }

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
            media.setOnVideoSizeChangedListener { _, width, height ->
                if (width > 0 && height > 0) proportions = width.toFloat() / height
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
        media.setSurface(surface)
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

/** The player of the file at [url]: it plays once it is [wanted] and there, and stops with the screen it is on. */
@Composable
internal fun rememberFilePlayer(url: String, wanted: Boolean = true): FilePlayer {
    val player = remember(url) { FilePlayer(url) }
    DisposableEffect(player) { onDispose(player::release) }
    LaunchedEffect(player, wanted) { if (wanted) player.open() }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { player.isAway = true }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { player.isAway = false }
    val isPlaying = player.deck.feed == Feed.PLAYING
    LaunchedEffect(player, isPlaying) {
        while (isPlaying) {
            player.tellProgress()
            delay(STEP_MS)
        }
    }
    return player
}

/** The name of the file at [url]. */
internal fun recordingName(url: String) = url.toUri().lastPathSegment ?: url
