package app.redacted.reader.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

private val OnDark = listOf(0xFF8AB4F8, 0xFFF2A65A, 0xFF81C995, 0xFFD7AEFB, 0xFFF28B82, 0xFF78D9EC).map(::Color)
private val OnLight = listOf(0xFF1A5FB4, 0xFFA34A00, 0xFF1E7A3A, 0xFF7B3FB0, 0xFFB3261E, 0xFF00707F).map(::Color)

/** Each speaker of a log has a color, in the order they first speak; after the sixth they come round again. */
@Composable
@ReadOnlyComposable
fun speakerColor(index: Int): Color {
    val colors = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) OnDark else OnLight
    return colors[index.mod(colors.size)]
}
