package app.redacted.reader.designsystem

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** How much is left at the very edge. */
private const val AT_EDGE = 0.45f

/** From nothing at the inner side to most at the edge, starting and ending gently, so no line shows where it begins. */
private val Gentle = listOf(0f to 0f, 0.25f to 0.1f, 0.5f to 0.35f, 0.75f to 0.72f, 1f to 1f)

/** The same soft fade as something laid over the end of what has more, in the [ground]'s color. */
fun fadeInto(ground: Color): Array<Pair<Float, Color>> =
    Gentle.map { (at, share) -> at to ground.copy(alpha = ground.alpha * share * (1 - AT_EDGE)) }.toTypedArray()

/**
 * Something that slides sideways fades a little at the side where it has more (a row of tabs wider than the page), over
 * whatever lies behind it. Goes before the `horizontalScroll` with the same [scroll], or on the lazy row it belongs to.
 */
fun Modifier.fadeWhereMore(scroll: ScrollableState, width: Dp = 32.dp): Modifier =
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
        drawContent()
        val fade = width.toPx().coerceAtMost(size.width / 2)
        val rtl = layoutDirection == LayoutDirection.Rtl
        // Only its strength matters: the mask keeps what is under it in proportion.
        val keep = Gentle.map { (at, share) -> at to Color.Black.copy(alpha = 1 - share * (1 - AT_EDGE)) }
        val kept = keep.toTypedArray()
        val mirrored = keep.map { (at, color) -> 1 - at to color }.reversed().toTypedArray()
        fun hide(atRight: Boolean) {
            val left = if (atRight) size.width - fade else 0f
            val brush = Brush.horizontalGradient(*if (atRight) kept else mirrored, startX = left, endX = left + fade)
            drawRect(brush, Offset(left, 0f), Size(fade, size.height), blendMode = BlendMode.DstIn)
        }
        if (scroll.canScrollForward) hide(atRight = !rtl)
        if (scroll.canScrollBackward) hide(atRight = rtl)
    }
