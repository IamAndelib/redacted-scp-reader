package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.redacted.reader.R
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.model.Block
import app.redacted.reader.model.LinkTarget

/** A sound on the page: one card; a tap plays it in the bar at the bottom while the reader reads on. */
@Composable
internal fun SoundCard(sound: Block.Sound, actions: BlockActions, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.card()
            .clickable(onClickLabel = stringResource(R.string.play), role = Role.Button) { actions.onLink(LinkTarget.Audio(sound.url)) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).background(colors.primary, CircleShape), Alignment.Center) {
            Glyph(Glyphs.PLAY, null, size = 22.dp, color = colors.onPrimary)
        }
        MediaWords(stringResource(R.string.sound), recordingName(sound.url), Modifier.weight(1f))
    }
}
