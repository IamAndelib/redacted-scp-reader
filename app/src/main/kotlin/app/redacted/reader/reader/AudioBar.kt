package app.redacted.reader.reader

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import kotlinx.coroutines.delay

/** A sound from the page, played at the bottom of the page while the reader goes on reading. */
@Composable
internal fun AudioBar(url: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    var playing by remember(url) { mutableStateOf(false) }
    var ready by remember(url) { mutableStateOf(false) }
    var failed by remember(url) { mutableStateOf(false) }
    var heard by remember(url) { mutableFloatStateOf(0f) }
    val player = remember(url) { MediaPlayer() }
    DisposableEffect(player) {
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).setUsage(AudioAttributes.USAGE_MEDIA).build(),
            )
            player.setOnPreparedListener {
                ready = true
                it.start()
                playing = true
            }
            player.setOnCompletionListener { playing = false }
            player.setOnErrorListener { _, _, _ ->
                failed = true
                playing = false
                true
            }
            player.setDataSource(url)
            player.prepareAsync()
        } catch (_: Exception) {
            failed = true
        }
        onDispose { player.release() }
    }
    // Away from the screen, the sound pauses.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        if (playing) {
            player.pause()
            playing = false
        }
    }
    LaunchedEffect(player, playing) {
        while (playing) {
            heard = player.currentPosition.toFloat() / player.duration.coerceAtLeast(1)
            delay(250)
        }
    }
    Surface(
        modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
    ) {
        Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            IconButton(
                {
                    if (playing) player.pause() else player.start()
                    playing = !playing
                },
                enabled = ready && !failed,
            ) {
                Glyph(if (playing) Glyphs.PAUSE else Glyphs.PLAY, stringResource(if (playing) R.string.pause else R.string.play))
            }
            Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Glyph(Glyphs.SOUND, null, size = 14.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(soundName(url), fontFamily = FactFont, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (failed) {
                    Stamp(stringResource(R.string.cannot_play), MaterialTheme.colorScheme.error, small = true)
                } else if (!ready) {
                    LiftingBars()
                } else {
                    LinearProgressIndicator({ heard }, Modifier.fillMaxWidth())
                }
            }
            IconButton(onClose) { Glyph(Glyphs.CLOSE, stringResource(R.string.close)) }
        }
    }
}

/** The name of the sound's file. */
internal fun soundName(url: String) = url.toUri().lastPathSegment ?: url
