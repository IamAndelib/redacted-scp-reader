package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.model.Block
import app.redacted.reader.original.VideoFrame
import app.redacted.reader.original.videoPlayer

/** A video on the page: it says where it plays from, and plays there, inside the page, once the reader asks. */
@Composable
internal fun VideoCard(video: Block.Video, modifier: Modifier = Modifier) {
    var playing by rememberSaveable(video) { mutableStateOf(false) }
    val site = when (video.site) {
        Block.Video.YOUTUBE -> "YouTube"
        Block.Video.VIMEO -> "Vimeo"
        else -> video.site
    }
    val player = videoPlayer(video.site, video.id)
    val name = stringResource(R.string.video_on, site.uppercase())
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainer)) {
        if (playing && player != null) {
            VideoFrame(player, name, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        } else {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(MaterialTheme.colorScheme.surfaceContainerHighest), Alignment.Center) {
                Glyph(Glyphs.PLAY, null, size = 40.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
            Text(name, fontFamily = FactFont, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
            if (!playing) {
                Text(stringResource(R.string.video_why), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row {
                    Button({ playing = true }, Modifier.heightIn(min = 48.dp), enabled = player != null) {
                        Glyph(Glyphs.PLAY, null, size = 16.dp)
                        Text(stringResource(R.string.play), Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
}
