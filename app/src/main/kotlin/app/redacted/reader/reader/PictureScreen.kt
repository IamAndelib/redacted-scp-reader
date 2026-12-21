package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.ViewerGround
import app.redacted.reader.designsystem.ViewerInk
import app.redacted.reader.designsystem.ViewerQuiet
import app.redacted.reader.designsystem.ViewerWords
import app.redacted.reader.model.Block
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.linkTarget
import app.redacted.reader.model.pictureAddress
import app.redacted.reader.model.plainText
import app.redacted.reader.model.siteOf
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import coil3.size.Precision

private const val CLOSEST = 6f
private const val DOUBLE_TAP = 2.5f

/** Sharp enough to look at closely. A picture of 12,000 pixels would not fit into memory. */
private const val SHARPEST = 2400

/**
 * The file's pictures full screen, on black, one at a time: the bar says which exhibit of the file this is, a swipe
 * goes to the next, dots under it show the same, and its caption and credit are at the bottom. Two fingers or a double
 * tap bring a picture closer; while it is closer, a swipe moves it instead of going on.
 */
@Composable
internal fun PictureScreen(exhibits: Exhibits, start: Int, loader: ImageLoader, onLink: (LinkTarget) -> Unit, onClose: () -> Unit) =
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val count = exhibits.pictures.size
        val pages = rememberPagerState(start.coerceIn(0, (count - 1).coerceAtLeast(0))) { count }
        var closer by remember { mutableStateOf(false) }
        val picture = exhibits.pictures.getOrNull(pages.currentPage) ?: return@Dialog
        Column(Modifier.fillMaxSize().background(ViewerGround).safeDrawingPadding()) {
            ExhibitBar(exhibits.file, pages.currentPage + 1, count, onClose)
            HorizontalPager(
                pages,
                Modifier.weight(1f).fillMaxWidth().testTag("exhibits"),
                userScrollEnabled = !closer,
                key = { it },
            ) { page ->
                val shown = exhibits.pictures[page]
                Closer(shown, loader, active = page == pages.currentPage) { closer = it }
            }
            if (count in 2..MOST_DOTS) Dots(count, pages.currentPage)
            Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(4.dp)) {
                if (picture.caption.isNotEmpty()) {
                    Text(
                        picture.caption.plainText(),
                        color = ViewerWords,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                CreditLine(picture.credit, ViewerQuiet)
                val source = picture.credit?.sourceUrl?.let(::linkTarget)
                val host = siteOf(picture.credit?.sourceUrl)
                if (source != null && source != LinkTarget.None && host != null) {
                    TextAction(host, { onLink(source) }, color = ViewerInk, inLine = true)
                }
            }
        }
    }

/** More than this many dots say nothing the bar doesn't say better. */
private const val MOST_DOTS = 10

@Composable
private fun ExhibitBar(file: String?, number: Int, count: Int, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val words =
            if (file != null) {
                stringResource(R.string.exhibit_of_file, file, number, count)
            } else {
                stringResource(R.string.exhibit, number, count)
            }
        Text(
            words,
            Modifier.weight(1f).semantics { heading() },
            color = ViewerWords,
            fontFamily = FactFont,
            fontSize = 12.sp,
            letterSpacing = 0.7.sp,
        )
        IconButton(onClose, Modifier.size(48.dp).background(ViewerInk.copy(alpha = 0.08f), CircleShape)) {
            Glyph(Glyphs.CLOSE, stringResource(R.string.close), color = ViewerInk)
        }
    }
}

@Composable
private fun Dots(count: Int, chosen: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp).clearAndSetSemantics {}, Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        repeat(count) { Box(Modifier.size(6.dp).background(if (it == chosen) ViewerInk else ViewerInk.copy(alpha = 0.25f), CircleShape)) }
    }
}

/** One picture, with the same margins as every other; it comes closer with two fingers or a double tap. */
@Composable
private fun Closer(picture: Block.Image, loader: ImageLoader, active: Boolean, onCloser: (Boolean) -> Unit) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var shift by remember { mutableStateOf(Offset.Zero) }
    var room by remember { mutableStateOf(IntSize.Zero) }
    fun move(to: Float, by: Offset) {
        zoom = to.coerceIn(1f, CLOSEST)
        val most = Offset(room.width * (zoom - 1) / 2, room.height * (zoom - 1) / 2)
        shift = (shift + by).let { Offset(it.x.coerceIn(-most.x, most.x), it.y.coerceIn(-most.y, most.y)) }
        onCloser(zoom > 1f)
    }
    // Back at its own size once the reader has gone on to another.
    LaunchedEffect(active) { if (!active) move(1f, Offset.Zero) }
    val fingers = rememberTransformableState { closer, moved, _ -> move(zoom * closer, moved) }
    val context = LocalContext.current
    val url = remember(picture.src) { pictureAddress(picture.src)?.url }
    var loading by remember { mutableStateOf(true) }
    Box(Modifier.fillMaxSize().padding(horizontal = 16.dp).onSizeChanged { room = it }) {
        AsyncImage(
            model = remember(url) { ImageRequest.Builder(context).data(url).size(SHARPEST, SHARPEST).precision(Precision.INEXACT).build() },
            contentDescription = picture.altText ?: stringResource(R.string.picture),
            imageLoader = loader,
            onState = { loading = it is AsyncImagePainter.State.Loading },
            modifier = Modifier.fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onDoubleTap = { move(if (zoom > 1f) 1f else DOUBLE_TAP, Offset.Zero) }) }
                // At its own size a sideways drag belongs to the pages.
                .transformable(fingers, canPan = { zoom > 1f })
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = shift.x
                    translationY = shift.y
                },
        )
        if (loading) Declassifying(Modifier.matchParentSize(), ink = ViewerWords, words = ViewerQuiet)
    }
}
