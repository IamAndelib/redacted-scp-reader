package app.redacted.reader.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.room.Deck
import app.redacted.reader.room.Feed
import app.redacted.reader.room.TimeLine
import app.redacted.reader.room.deckTime

/** A sound from the page, played at the bottom of the page while the reader goes on reading. */
@Composable
internal fun AudioBar(url: String, onClose: () -> Unit) = SoundControls(rememberFilePlayer(url).deck, recordingName(url), onClose)

/** What the bar of a sound shows: play or pause, its [name], how far it is, and the line to move through it. */
@Composable
internal fun SoundControls(deck: Deck, name: String, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val isThere = deck.feed != Feed.LOADING && deck.feed != Feed.LOST
    Surface(
        Modifier.fillMaxWidth(),
        color = colors.surfaceContainerHigh,
        shape = Rounding.Sheet,
    ) {
        Row(
            Modifier.heightIn(
                min = 64.dp,
            ).padding(horizontal = 8.dp).padding(top = if (isThere) 12.dp else 0.dp, bottom = if (isThere) 6.dp else 0.dp),
            Arrangement.spacedBy(4.dp),
            Alignment.CenterVertically,
        ) {
            val isPlaying = deck.feed == Feed.PLAYING
            IconButton({ if (deck.feed == Feed.ENDED) deck.replay() else deck.toggle() }, enabled = isThere) {
                Glyph(if (isPlaying) Glyphs.PAUSE else Glyphs.PLAY, stringResource(if (isPlaying) R.string.pause else R.string.play))
            }
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Glyph(Glyphs.SOUND, null, size = 14.dp, color = colors.onSurfaceVariant)
                    Text(
                        name,
                        Modifier.weight(1f),
                        fontFamily = FactFont,
                        fontSize = TextSize.PLAIN,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isThere && deck.length > 0) {
                        val time = "${deckTime(deck.position)} / ${deckTime(deck.length)}"
                        Text(time, color = colors.onSurfaceVariant, fontFamily = FactFont, fontSize = TextSize.FINE)
                    }
                }
                when (deck.feed) {
                    Feed.LOST -> Stamp(stringResource(R.string.cannot_play), colors.error, Modifier.padding(top = 6.dp), small = true)
                    Feed.LOADING -> LiftingBars(Modifier.padding(top = 6.dp))
                    else -> TimeLine(deck, colors.primary, rest = colors.onSurfaceVariant.copy(alpha = 0.4f))
                }
            }
            IconButton(onClose) { Glyph(Glyphs.CLOSE, stringResource(R.string.close)) }
        }
    }
}
