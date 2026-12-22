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

/**
 * Something that slides sideways fades out at the side where it has more (a row of tabs wider than the page), over
 * whatever lies behind it. Goes before the `horizontalScroll` with the same [scroll], or on the lazy row it belongs to.
 */
fun Modifier.fadeWhereMore(scroll: ScrollableState, width: Dp = 32.dp): Modifier =
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
        drawContent()
        val fade = width.toPx().coerceAtMost(size.width / 2)
        val rtl = layoutDirection == LayoutDirection.Rtl
        // Only its strength matters: the mask keeps what is under it in proportion.
        val keep = listOf(Color.Black, Color.Transparent)
        fun hide(atRight: Boolean) {
            val left = if (atRight) size.width - fade else 0f
            val brush = Brush.horizontalGradient(if (atRight) keep else keep.reversed(), left, left + fade)
            drawRect(brush, Offset(left, 0f), Size(fade, size.height), blendMode = BlendMode.DstIn)
        }
        if (scroll.canScrollForward) hide(atRight = !rtl)
        if (scroll.canScrollBackward) hide(atRight = rtl)
    }
