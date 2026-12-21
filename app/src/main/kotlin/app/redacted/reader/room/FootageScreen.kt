package app.redacted.reader.room

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import app.redacted.reader.R
import app.redacted.reader.original.WebFeed
import app.redacted.reader.original.VideoStill
import app.redacted.reader.original.WebFeedStage
import app.redacted.reader.original.videoStill
import app.redacted.reader.original.videoPlayer

/**
 * An outside feed (YouTube or Vimeo, [site] and [id]) in the viewing room, as a screen of its own: a web view's video
 * shows only in the app's own window, never in a dialog's over it. [name] says whose it is; [onOriginal] opens the
 * wiki's page when the feed may not play in apps.
 */
@Composable
fun FootageScreen(site: String, id: String, name: String, onOriginal: () -> Unit, onClose: () -> Unit) {
    val player = videoPlayer(site, id) ?: return onClose()
    val feed = remember(player) { WebFeed(site, player) }
    val deck = remember(feed) { Deck(feed).also { feed.deck = it } }
    ViewingRoom(
        kind = stringResource(R.string.external_feed),
        name = name,
        deck = deck,
        stage = { WebFeedStage(feed, it) },
        onOriginal = onOriginal,
        onClose = onClose,
        still = videoStill(site, id)?.let { address -> { VideoStill(address, it) } },
        grow = growingStill(site, id),
    )
}
