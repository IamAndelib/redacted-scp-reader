package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.model.Block
import app.redacted.reader.original.videoPlayer

/** A video on the page: one card that says where it plays from; a tap opens the viewing room. */
@Composable
internal fun VideoCard(video: Block.Video, actions: BlockActions, modifier: Modifier = Modifier) {
    val site = siteName(video.site).uppercase()
    val name = listOfNotNull(LocalExhibits.current?.file, site).joinToString(" · ")
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(enabled = videoPlayer(video.site, video.id) != null, role = Role.Button) { actions.onVideo(video, name) },
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(MaterialTheme.colorScheme.surfaceContainerHighest), Alignment.Center) {
            Glyph(Glyphs.PLAY, null, size = 40.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.video_on, site), fontFamily = FactFont, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
            Text(stringResource(R.string.video_why), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun siteName(site: String) = when (site) {
    Block.Video.YOUTUBE -> "YouTube"
    Block.Video.VIMEO -> "Vimeo"
    else -> site
}
