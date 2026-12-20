package app.redacted.reader.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Draft colors from the first prototype. Change them here only: screens use MaterialTheme, never these values.
private val Amber = Color(0xFFF2C14E)
private val Ink = Color(0xFF0F1113)
private val Paper = Color(0xFFECEAE6)

// Every role is set. One that is left out falls back to Material's purple.
internal val DarkColors = darkColorScheme(
    primary = Amber,
    onPrimary = Ink,
    primaryContainer = Color(0xFF4A3C17),
    onPrimaryContainer = Color(0xFFFFE3A0),
    inversePrimary = Color(0xFF7A5900),
    secondary = Amber,
    onSecondary = Ink,
    secondaryContainer = Color(0xFF3A3424),
    onSecondaryContainer = Amber,
    tertiary = Color(0xFFC9CED4),
    onTertiary = Ink,
    tertiaryContainer = Color(0xFF2C3137),
    onTertiaryContainer = Paper,
    background = Ink,
    onBackground = Paper,
    surface = Ink,
    onSurface = Paper,
    surfaceVariant = Color(0xFF22262B),
    onSurfaceVariant = Color(0xFFA3A8AE),
    surfaceTint = Amber,
    inverseSurface = Paper,
    inverseOnSurface = Ink,
    outline = Color(0xFF4A5058),
    outlineVariant = Color(0xFF2C3137),
    surfaceBright = Color(0xFF2C3137),
    surfaceDim = Ink,
    surfaceContainerLowest = Color(0xFF0A0C0E),
    surfaceContainerLow = Color(0xFF14171A),
    surfaceContainer = Color(0xFF181B1F),
    surfaceContainerHigh = Color(0xFF1E2226),
    surfaceContainerHighest = Color(0xFF262A2F),
)

internal val LightColors = lightColorScheme(
    primary = Color(0xFF7A5900),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE3A0),
    onPrimaryContainer = Color(0xFF3A2A00),
    inversePrimary = Amber,
    secondary = Color(0xFF7A5900),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF6E3B5),
    onSecondaryContainer = Color(0xFF4A3600),
    tertiary = Color(0xFF4A5058),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE3E1DB),
    onTertiaryContainer = Color(0xFF1F1D1A),
    background = Color(0xFFFAF8F3),
    onBackground = Color(0xFF1F1D1A),
    surface = Color(0xFFFAF8F3),
    onSurface = Color(0xFF1F1D1A),
    surfaceVariant = Color(0xFFE9E5DC),
    onSurfaceVariant = Color(0xFF57534C),
    surfaceTint = Color(0xFF7A5900),
    inverseSurface = Color(0xFF2F2D29),
    inverseOnSurface = Color(0xFFF5F2EC),
    outline = Color(0xFF857F74),
    outlineVariant = Color(0xFFD6D1C6),
    surfaceBright = Color(0xFFFAF8F3),
    surfaceDim = Color(0xFFDDD9CF),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF5F2EC),
    surfaceContainer = Color(0xFFF0EDE6),
    surfaceContainerHigh = Color(0xFFEAE7DF),
    surfaceContainerHighest = Color(0xFFE4E1D8),
)

/** The look of the app around the articles. The page being read has its own colors: [ReaderColors]. */
@Composable
fun RedactedTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
