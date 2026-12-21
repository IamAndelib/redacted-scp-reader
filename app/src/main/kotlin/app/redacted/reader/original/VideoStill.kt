package app.redacted.reader.original

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import app.redacted.reader.model.Block
import app.redacted.reader.reader.LocalPictures
import coil3.compose.AsyncImage

/** Where a video's still comes from: YouTube's picture server; none for other sites, whose card stays dark. */
internal fun videoStill(site: String, id: String): String? = when (site) {
    Block.Video.YOUTUBE -> "https://i.ytimg.com/vi/$id/hqdefault.jpg"
    else -> null
}

/** How bright the still shows: a little darker, as on a monitor that's off. */
private const val MONITOR = 0.7f

/** A video's still at [address], filling [modifier] and dimmed as on a monitor; nothing while it loads or when it can't. */
@Composable
internal fun VideoStill(address: String, modifier: Modifier) {
    val loader = LocalPictures.current ?: return
    AsyncImage(
        model = address,
        contentDescription = null,
        imageLoader = loader,
        modifier = modifier,
        contentScale = ContentScale.Crop,
        colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(MONITOR, MONITOR, MONITOR, 1f) }),
    )
}
