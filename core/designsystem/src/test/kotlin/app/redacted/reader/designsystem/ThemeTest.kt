package app.redacted.reader.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeTest {
    /** A role that isn't set falls back to Material's purple, which then shows up in some component. */
    @Test
    fun `no color of Material's own palette is left`() {
        assertEquals(emptyList<String>(), leftovers(DarkColors, darkColorScheme()))
        assertEquals(emptyList<String>(), leftovers(LightColors, lightColorScheme()))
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
