package app.redacted.reader.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.dp

/** How a touched link of this [color] lights up: brighter, with a faint glow round its words. [share] is how much of it, up to 1. */
@Composable
fun litLink(color: Color = MaterialTheme.colorScheme.primary, share: Float = 1f): SpanStyle {
    val bright = if (MaterialTheme.colorScheme.background.luminance() < 0.18f) lerp(color, Color.White, 0.55f) else vivid(color)
    val lit = lerp(color, bright, share)
    return SpanStyle(lit, shadow = Shadow(lit.copy(alpha = 0.3f * share), blurRadius = with(LocalDensity.current) { 3.dp.toPx() }))
}

/** The same hue at its full light: on a light page anything near white would look faded, not lit. A gray only gets lighter. */
private fun vivid(color: Color): Color {
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(color.toArgb(), it) }
    val (hue, saturation) = hsv
    return lerp(lerp(color, Color.White, 0.35f), Color.hsv(hue, saturation, 1f), saturation)
}
