package app.redacted.reader.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import app.redacted.reader.model.ReaderTheme
import app.redacted.reader.model.Scheme
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeTest {
    /** A role that isn't set falls back to Material's purple, which then shows up in some component. */
    @Test
    fun `no color of Material's own palette is left`() = Scheme.entries.forEach { scheme ->
        assertEquals("$scheme", emptyList<String>(), leftovers(scheme.colors(dark = true), darkColorScheme()))
        assertEquals("$scheme", emptyList<String>(), leftovers(scheme.colors(dark = false), lightColorScheme()))
    }

    @Test
    fun `text is readable in every scheme`() = everyLook { look, colors ->
        with(colors) {
            listOf(background, surface, surfaceContainer, surfaceContainerHigh).forEach { behind ->
                assertReadable("$look text", onSurface, behind)
                assertReadable("$look second text", onSurfaceVariant, behind)
                assertReadable("$look accent", primary, behind)
            }
            assertReadable("$look button", onPrimary, primary)
        }
    }

    @Test
    fun `a page in a color of its own leaves nothing of Material's palette either`() = Scheme.entries.forEach { scheme ->
        ReaderTheme.entries.forEach { theme ->
            val standard = if (theme.isDark) darkColorScheme() else lightColorScheme()
            assertEquals("$theme in $scheme", emptyList<String>(), leftovers(theme.material(scheme), standard))
        }
    }

    private fun leftovers(ours: ColorScheme, defaults: ColorScheme): List<String> {
        val standard = roles(defaults)
        return roles(ours).filter { (role, color) -> color == standard[role] && color !in NEUTRAL }.keys.toList()
    }

    private fun roles(colors: ColorScheme): Map<String, Color> = with(colors) {
        mapOf(
            "primary" to primary, "onPrimary" to onPrimary, "inversePrimary" to inversePrimary,
            "primaryContainer" to primaryContainer, "onPrimaryContainer" to onPrimaryContainer,
            "secondary" to secondary, "onSecondary" to onSecondary,
            "secondaryContainer" to secondaryContainer, "onSecondaryContainer" to onSecondaryContainer,
            "tertiary" to tertiary, "onTertiary" to onTertiary,
            "tertiaryContainer" to tertiaryContainer, "onTertiaryContainer" to onTertiaryContainer,
            "background" to background, "onBackground" to onBackground, "surface" to surface, "onSurface" to onSurface,
            "surfaceVariant" to surfaceVariant, "onSurfaceVariant" to onSurfaceVariant, "surfaceTint" to surfaceTint,
            "inverseSurface" to inverseSurface, "inverseOnSurface" to inverseOnSurface,
            "outline" to outline, "outlineVariant" to outlineVariant,
            "surfaceBright" to surfaceBright, "surfaceDim" to surfaceDim,
            "surfaceContainerLowest" to surfaceContainerLowest, "surfaceContainerLow" to surfaceContainerLow,
            "surfaceContainer" to surfaceContainer, "surfaceContainerHigh" to surfaceContainerHigh,
            "surfaceContainerHighest" to surfaceContainerHighest,
        )
    }

    private companion object {
        val NEUTRAL = setOf(Color.White, Color.Black)
    }
}
