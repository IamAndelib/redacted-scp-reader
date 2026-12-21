package app.redacted.reader.reader

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
            player.setAudioAttributes(AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).setUsage(AudioAttributes.USAGE_MEDIA).build())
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
    LaunchedEffect(player, playing) {
        while (playing) {
            heard = player.currentPosition.toFloat() / player.duration.coerceAtLeast(1)
            delay(250)
        }
    }
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)) {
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
                    Text(fileOf(url), fontFamily = FactFont, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (failed) {
                    Text(stringResource(R.string.cannot_play), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LinearProgressIndicator({ heard }, Modifier.fillMaxWidth())
                }
            }
            IconButton(onClose) { Glyph(Glyphs.CLOSE, stringResource(R.string.close)) }
        }
    }
}

/** Asks before a sound from a server that isn't the wiki's plays: that server learns who listens. */
@Composable
internal fun AskToPlay(url: String, onPlay: () -> Unit, onCancel: () -> Unit) = AlertDialog(
    onDismissRequest = onCancel,
    title = { Text(stringResource(R.string.play_sound_from, Uri.parse(url).host.orEmpty().uppercase())) },
    text = { Text(stringResource(R.string.play_sound_why)) },
    confirmButton = { TextButton(onPlay) { Text(stringResource(R.string.play)) } },
    dismissButton = { TextButton(onCancel) { Text(stringResource(R.string.not_now)) } },
)

private fun fileOf(url: String) = Uri.parse(url).lastPathSegment ?: url
