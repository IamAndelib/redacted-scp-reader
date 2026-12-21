package app.redacted.reader.reader

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Which page decides the color of the clock and the battery at the top of the phone. While one page slides over another,
 * both are there, and the one that came last counts.
 */
class BarIcons {
    private val pages = mutableStateListOf<Page>()

    /** Whether the page on top is light. Null without a page. */
    val onLight: Boolean? get() = pages.lastOrNull()?.light

    /** Call it inside the colors of a page; a page drawn in its own colors says whether it is [light]. */
    @Composable
    fun Follow(light: Boolean = MaterialTheme.colorScheme.background.luminance() > 0.5f) {
        DisposableEffect(this, light) {
            val page = Page(light)
            pages += page
            onDispose { pages.removeAll { it === page } }
        }
    }

    /** Colors the icons, in one place for the whole app. */
    @Composable
    fun Apply() {
        val light = onLight ?: (MaterialTheme.colorScheme.background.luminance() > 0.5f)
        val view = LocalView.current
        val window = LocalActivity.current?.window ?: return
        SideEffect {
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = light
                isAppearanceLightNavigationBars = light
            }
        }
    }

    private class Page(val light: Boolean)
}

val LocalBarIcons = staticCompositionLocalOf { BarIcons() }
