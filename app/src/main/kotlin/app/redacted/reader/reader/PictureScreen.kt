package app.redacted.reader.reader

import androidx.compose.foundation.background
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.redacted.reader.R
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.PictureCredit
import app.redacted.reader.model.linkTarget
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision

private const val CLOSEST = 6f
private const val DOUBLE_TAP = 2.5f

/** Sharp enough to look at closely. A picture of 12,000 pixels would not fit into memory. */
private const val SHARPEST = 2400

/** One picture alone, on black. Two fingers or a double tap bring it closer. */
@Composable
internal fun PictureScreen(
    url: String,
    description: String,
    credit: PictureCredit?,
    loader: ImageLoader,
    onLink: (LinkTarget) -> Unit,
    onClose: () -> Unit,
) = Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var shift by remember { mutableStateOf(Offset.Zero) }
    var room by remember { mutableStateOf(IntSize.Zero) }
    fun move(to: Float, by: Offset) {
        zoom = to.coerceIn(1f, CLOSEST)
        val most = Offset(room.width * (zoom - 1) / 2, room.height * (zoom - 1) / 2)
        shift = (shift + by).let { Offset(it.x.coerceIn(-most.x, most.x), it.y.coerceIn(-most.y, most.y)) }
    }
    val fingers = rememberTransformableState { closer, moved, _ -> move(zoom * closer, moved) }
    val context = LocalContext.current
    Box(Modifier.fillMaxSize().background(Color.Black).onSizeChanged { room = it }) {
        AsyncImage(
            model = remember(url) { ImageRequest.Builder(context).data(url).size(SHARPEST, SHARPEST).precision(Precision.INEXACT).build() },
            contentDescription = description,
            imageLoader = loader,
            modifier = Modifier.fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onDoubleTap = { move(if (zoom > 1f) 1f else DOUBLE_TAP, Offset.Zero) }) }
                .transformable(fingers)
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = shift.x
                    translationY = shift.y
                },
        )
        val ground = Color.Black.copy(alpha = 0.6f)
        IconButton(onClose, Modifier.safeDrawingPadding().align(Alignment.TopEnd).padding(8.dp).size(48.dp).background(ground)) {
            Glyph(Glyphs.CLOSE, stringResource(R.string.close), color = Color.White)
        }
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(ground).safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            CreditLine(credit, Color.White)
            val source = credit?.sourceUrl?.let(::linkTarget)
            val host = credit?.sourceHost()
            if (source != null && source != LinkTarget.None && host != null) TextAction(host, { onLink(source) }, Modifier.offset(x = (-6).dp), color = Color.White)
        }
    }
}
