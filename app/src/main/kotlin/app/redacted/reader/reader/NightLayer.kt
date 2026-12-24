package app.redacted.reader.reader

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import app.redacted.reader.designsystem.NightBlack
import app.redacted.reader.designsystem.nightWarmth
import app.redacted.reader.model.ReaderSettings

/** How dark the page gets at the lowest brightness, for each percent below the phone's own. */
private const val DARKER = 0.0085f
private const val WARMER = 0.006f

/** What lies over all that is read: nothing, or a darker and a warmer layer. */
internal data class NightLayer(val dark: Float = 0f, val warm: Float = 0f) {
    companion object {
        val None = NightLayer()
    }
}

/** Nothing either while the settings are still read. */
internal fun ReaderSettings?.nightLayer() = if (this == null) NightLayer.None else NightLayer((100 - brightness) * DARKER, warmth * WARMER)

/** A sheet or a dialog is a window of its own: it puts the layer over itself. */
internal val LocalNightLayer = compositionLocalOf { NightLayer.None }

/**
 * Darkens and warms what is drawn here. The phone's own brightness is left alone: setting it would switch off its
 * automatic one, and in a dark room could make the screen brighter.
 */
internal fun Modifier.under(layer: NightLayer) = if (layer == NightLayer.None) {
    this
} else {
    drawWithContent {
        drawContent()
        // Modulate multiplies too, on every Android; Multiply isn't there on old ones, and would tint what is see-through.
        if (layer.warm > 0f) drawRect(nightWarmth(layer.warm), blendMode = BlendMode.Modulate)
        if (layer.dark > 0f) drawRect(NightBlack, alpha = layer.dark)
    }
}
