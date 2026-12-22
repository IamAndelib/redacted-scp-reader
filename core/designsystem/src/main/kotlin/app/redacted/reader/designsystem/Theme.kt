package app.redacted.reader.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.redacted.reader.model.ReaderTheme
import app.redacted.reader.model.Scheme

/** The nine colors a scheme is made of. [edge] outlines controls, [line] separates rows. */
private data class Palette(
    val background: Color,
    val card: Color,
    val sheet: Color,
    val ink: Color,
    val mute: Color,
    val line: Color,
    val edge: Color,
    val accent: Color,
    val onAccent: Color,
)

private data class Look(val dark: Palette, val light: Palette)

// Change colors here only: screens use MaterialTheme, never these values.
private val Looks = mapOf(
    Scheme.BLACKOUT to Look(
        dark = Palette(
            Color(0xFF000000), Color(0xFF141618), Color(0xFF202326), Color(0xFFE6E2DA), Color(0xFFA3A8AE),
            Color(0xFF2A2E33), Color(0xFF737A83), Color(0xFFE6E2DA), Color(0xFF000000),
        ),
        light = Palette(
            Color(0xFFFAF8F3), Color(0xFFF1EEE6), Color(0xFFE8E4DA), Color(0xFF1F1D1A), Color(0xFF5C574F),
            Color(0xFFD9D4C8), Color(0xFF7F796E), Color(0xFF1F1D1A), Color(0xFFFAF8F3),
        ),
    ),
    Scheme.CONCRETE to Look(
        dark = Palette(
            Color(0xFF2E3135), Color(0xFF383C41), Color(0xFF444950), Color(0xFFF0EEEA), Color(0xFFC6CACF),
            Color(0xFF50555C), Color(0xFFA3A9B1), Color(0xFFB9D3E6), Color(0xFF2E3135),
        ),
        light = Palette(
            Color(0xFFE9EAEB), Color(0xFFDDDFE1), Color(0xFFD0D3D6), Color(0xFF1E2124), Color(0xFF4A4F55),
            Color(0xFFC0C4C8), Color(0xFF6A7077), Color(0xFF2F4D63), Color(0xFFE9EAEB),
        ),
    ),
    Scheme.NIGHT_SHIFT to Look(
        dark = Palette(
            Color(0xFF0E1420), Color(0xFF162031), Color(0xFF1F2B40), Color(0xFFDFE6F2), Color(0xFF9DABC2),
            Color(0xFF2A3850), Color(0xFF6C7E9C), Color(0xFF8DB8FF), Color(0xFF0E1420),
        ),
        light = Palette(
            Color(0xFFF4F7FC), Color(0xFFE8EEF8), Color(0xFFDBE4F2), Color(0xFF16202F), Color(0xFF4E5B70),
            Color(0xFFCDD8E8), Color(0xFF6F7D94), Color(0xFF1F4FA3), Color(0xFFF4F7FC),
        ),
    ),
    Scheme.AMNESTIC to Look(
        dark = Palette(
            Color(0xFF16121D), Color(0xFF211B2B), Color(0xFF2D253A), Color(0xFFEAE4F1), Color(0xFFAFA3BF),
            Color(0xFF3A3049), Color(0xFF83769A), Color(0xFFC9A7FF), Color(0xFF16121D),
        ),
        light = Palette(
            Color(0xFFFAF6FD), Color(0xFFF1E9F8), Color(0xFFE6DAF1), Color(0xFF231A2E), Color(0xFF5F5270),
            Color(0xFFDCCFE8), Color(0xFF80718F), Color(0xFF6A35B0), Color(0xFFFAF6FD),
        ),
    ),
    Scheme.COLD_CASE to Look(
        dark = Palette(
            Color(0xFF1A1613), Color(0xFF26201B), Color(0xFF332B25), Color(0xFFEFE5D6), Color(0xFFB5A793),
            Color(0xFF40362E), Color(0xFF8B7C6A), Color(0xFFB4BCEA), Color(0xFF1A1613),
        ),
        light = Palette(
            Color(0xFFF6EEDF), Color(0xFFEEE4D0), Color(0xFFE6DAC2), Color(0xFF33271B), Color(0xFF604F3A),
            Color(0xFFD5C5A7), Color(0xFF7F6D56), Color(0xFF41488A), Color(0xFFF6EEDF),
        ),
    ),
    Scheme.MEMETIC to Look(
        dark = Palette(
            Color(0xFF1A1218), Color(0xFF271A23), Color(0xFF35242F), Color(0xFFF3E4EC), Color(0xFFBDA3B1),
            Color(0xFF442F3C), Color(0xFF937687), Color(0xFFFF9FCB), Color(0xFF1A1218),
        ),
        light = Palette(
            Color(0xFFFDF5F9), Color(0xFFF7E7EF), Color(0xFFEFD7E3), Color(0xFF2E1823), Color(0xFF6E4F5F),
            Color(0xFFE6CBD8), Color(0xFF8F6E7F), Color(0xFF98207C), Color(0xFFFDF5F9),
        ),
    ),
)

internal fun Scheme.colors(dark: Boolean): ColorScheme {
    val look = Looks.getValue(this)
    return if (dark) look.dark.over(darkColorScheme()) else look.light.over(lightColorScheme())
}

/** Every role is set, apart from errors. One that is left out falls back to Material's purple. */
private fun Palette.over(defaults: ColorScheme) = defaults.copy(
    primary = accent, onPrimary = onAccent, primaryContainer = sheet, onPrimaryContainer = ink,
    secondary = accent, onSecondary = onAccent, secondaryContainer = sheet, onSecondaryContainer = ink,
    tertiary = accent, onTertiary = onAccent, tertiaryContainer = sheet, onTertiaryContainer = ink,
    background = background, onBackground = ink, surface = background, onSurface = ink,
    surfaceVariant = sheet, onSurfaceVariant = mute, surfaceTint = accent,
    inverseSurface = ink, inverseOnSurface = background, inversePrimary = background,
    outline = edge, outlineVariant = line,
    surfaceBright = sheet, surfaceDim = background, surfaceContainerLowest = background,
    surfaceContainerLow = card, surfaceContainer = card, surfaceContainerHigh = sheet, surfaceContainerHighest = sheet,
)

/** The look of the app. The page being read can have its own colors: [PageTheme]. */
@Composable
fun RedactedTheme(scheme: Scheme = Scheme.NIGHT_SHIFT, dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalScheme provides scheme) {
        MaterialTheme(scheme.colors(dark), typography = AppTypography) { Inked(content) }
    }
}

internal val LocalScheme = staticCompositionLocalOf { Scheme.NIGHT_SHIFT }

/** For the page being read, in the colors the reader picked. Without a choice it looks like the app around it. */
@Composable
fun PageTheme(theme: ReaderTheme?, content: @Composable () -> Unit) {
    val scheme = LocalScheme.current
    val colors = if (theme == null) MaterialTheme.colorScheme else remember(theme, scheme) { theme.material(scheme) }
    MaterialTheme(colors) { Inked(content) }
}

/** Without it, whatever isn't on a surface of its own is drawn black, also on a dark page. */
@Composable
private fun Inked(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground, content)
}

internal fun ReaderTheme.material(scheme: Scheme): ColorScheme = with(colors(scheme)) {
    Palette(
        page, card, sheet = lerp(page, text, 0.12f), ink = text, mute = quiet,
        line = lerp(page, text, 0.18f), edge = lerp(page, text, 0.5f), accent = link, onAccent = page,
    ).over(if (isDark) darkColorScheme() else lightColorScheme())
}

/** The accent of the reader's look on its dark side, for controls on a viewer's black whatever the theme. */
@Composable
@ReadOnlyComposable
fun viewerAccent(): Color = Looks.getValue(LocalScheme.current).dark.accent

/** Marks drawn on [viewerAccent]. */
@Composable
@ReadOnlyComposable
fun onViewerAccent(): Color = Looks.getValue(LocalScheme.current).dark.onAccent
