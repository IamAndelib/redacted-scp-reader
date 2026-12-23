package app.redacted.reader.reader

import androidx.compose.foundation.AndroidEmbeddedExternalSurface
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.ViewerGround
import app.redacted.reader.designsystem.ViewerQuiet
import app.redacted.reader.designsystem.ViewerWords
import app.redacted.reader.model.Block
import app.redacted.reader.original.VideoStill
import app.redacted.reader.room.Deck
import app.redacted.reader.room.Feed
import app.redacted.reader.room.TimeLine
import app.redacted.reader.room.ViewingRoom
import app.redacted.reader.room.deckTime
import app.redacted.reader.room.scanLines

/** A video on the wiki's own servers: it plays in its place in the page after a tap, and in the viewing room when it is to fill the screen. */
@Composable
internal fun FootageCard(footage: Block.Footage, actions: BlockActions, modifier: Modifier = Modifier) {
    var started by remember { mutableStateOf(false) }
    var full by remember { mutableStateOf(false) }
    val player = rememberFilePlayer(footage.url, started)
    val deck = player.deck
    val onOriginal = { actions.onOpenOriginal(null) }
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(cardGround())) {
        if (deck.feed == Feed.LOST && !full) {
            CannotShow(deck::retry, stamp = R.string.cannot_play, onOriginal = onOriginal)
        } else {
            val press = { if (started) deck.press() else started = true }
            Monitor(footage, player, started, inRoom = full, press)
            FootageBar(deck, started, press) { full = true }
        }
    }
    if (full) {
        PageDialog({ full = false }, ViewerGround) {
            ViewingRoom(
                kind = stringResource(R.string.recovered_footage),
                name = listOfNotNull(LocalExhibits.current?.file, recordingName(footage.url)).joinToString(" · "),
                deck = deck,
                stage = { FootageStage(player, it) },
                onOriginal = onOriginal,
                onClose = { full = false },
            )
        }
    }
}

/** What the one button of a recording does: play, pause, or start over at its end. */
private fun Deck.press() = if (feed == Feed.ENDED) replay() else toggle()

/** The picture: the page's own still until it plays, a play button over it whenever it doesn't. */
@Composable
private fun Monitor(footage: Block.Footage, player: FilePlayer, started: Boolean, inRoom: Boolean, onPress: () -> Unit) {
    val feed = player.deck.feed
    val loading = started && feed == Feed.LOADING
    val label = stringResource(if (feed == Feed.PLAYING) R.string.pause else R.string.play)
    Box(
        Modifier.fillMaxWidth().aspectRatio(16f / 9f).testTag("footage").background(ViewerGround)
            .clickable(enabled = !loading, onClickLabel = label, role = Role.Button, onClick = onPress),
        Alignment.Center,
    ) {
        if (started && !inRoom) FootageStage(player, Modifier.fillMaxSize())
        // The still stays until the video is there.
        if (!started || loading) {
            Box(Modifier.matchParentSize().scanLines()) { footage.poster?.let { VideoStill(it, Modifier.matchParentSize()) } }
        }
        when {
            loading -> Declassifying(Modifier.matchParentSize(), ink = ViewerWords, words = ViewerQuiet)

            feed != Feed.PLAYING -> Box(
                Modifier.size(56.dp).background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f), CircleShape),
                Alignment.Center,
            ) { Glyph(Glyphs.PLAY, null, size = 28.dp, color = ViewerWords) }
        }
    }
}

@Composable
private fun FootageBar(deck: Deck, started: Boolean, onPress: () -> Unit, onFill: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val isThere = started && deck.feed != Feed.LOADING
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        val isPlaying = deck.feed == Feed.PLAYING
        IconButton(onPress, enabled = isThere || !started) {
            Glyph(if (isPlaying) Glyphs.PAUSE else Glyphs.PLAY, stringResource(if (isPlaying) R.string.pause else R.string.play))
        }
        TimeLine(deck, colors.primary, rest = colors.onSurfaceVariant.copy(alpha = 0.4f), Modifier.weight(1f))
        Text(
            listOfNotNull(deckTime(deck.position), deck.length.takeIf { it > 0 }?.let(::deckTime)).joinToString(" / "),
            Modifier.padding(start = 10.dp),
            color = colors.onSurfaceVariant,
            fontFamily = FactFont,
            fontSize = 12.sp,
        )
        IconButton(onFill, enabled = isThere) { Glyph(Glyphs.EXPAND, stringResource(R.string.fill_screen), size = 18.dp) }
    }
}

/** The video itself, whole, in the middle of the room it has. */
@Composable
private fun FootageStage(player: FilePlayer, modifier: Modifier) = Box(modifier, Alignment.Center) {
    AndroidEmbeddedExternalSurface(Modifier.aspectRatio(player.proportions ?: (16f / 9f))) {
        onSurface { surface, _, _ ->
            player.surface = surface
            // The page's and the room's come and go in any order: one that goes doesn't take the other's place away.
            surface.onDestroyed { if (player.surface === surface) player.surface = null }
        }
    }
}
