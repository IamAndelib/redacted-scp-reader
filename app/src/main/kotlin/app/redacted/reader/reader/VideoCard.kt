package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.ViewerWords
import app.redacted.reader.designsystem.oneStepUp
import app.redacted.reader.model.Block
import app.redacted.reader.original.VideoStill
import app.redacted.reader.original.videoPlayer
import app.redacted.reader.original.videoStill
import app.redacted.reader.room.growingStill
import app.redacted.reader.room.scanLines

/** A video on the page: one card that says where it plays from; a tap opens the viewing room. */
@Composable
internal fun VideoCard(video: Block.Video, actions: BlockActions, modifier: Modifier = Modifier) {
    val site = siteName(video.site).uppercase()
    val card = cardGround()
    val name = listOfNotNull(LocalExhibits.current?.file, site).joinToString(" · ")
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(card)
            .clickable(enabled = videoPlayer(video.site, video.id) != null, role = Role.Button) { actions.onVideo(video, name) },
    ) {
        // The video's still on a monitor; dark while it loads, or for a site with none.
        Box(
            Modifier.fillMaxWidth().aspectRatio(
                16f / 9f,
            ).then(growingStill(video.site, video.id)).testTag("monitor").background(oneStepUp(card)),
            Alignment.Center,
        ) {
            Box(Modifier.matchParentSize().scanLines()) {
                videoStill(video.site, video.id)?.let { VideoStill(it, Modifier.matchParentSize()) }
            }
            Box(Modifier.size(56.dp).background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f), CircleShape), Alignment.Center) {
                Glyph(Glyphs.PLAY, null, size = 28.dp, color = ViewerWords)
            }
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
