package app.redacted.reader.reader

import android.os.Build
import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/**
 * Which page decides the color of the clock and the battery at the top of the phone. While one page slides over another,
 * both are there, and the one that came last counts.
 */
class BarIcons {
    private val pages = mutableStateListOf<Page>()

    /** Whether the page on top is light. Null without a page. */
    val onLight: Boolean? get() = pages.lastOrNull()?.light

    /**
     * Call it inside the colors of a page. A page drawn in its own colors says whether it is [light], one under a
     * [NightLayer] that it is [dimmed].
     */
    @Composable
    fun Follow(light: Boolean = MaterialTheme.colorScheme.background.luminance() > 0.5f, dimmed: Boolean = false) {
        DisposableEffect(this, light, dimmed) {
            val page = Page(light, dimmed)
            pages += page
            onDispose { pages.removeAll { it === page } }
        }
    }

    /** Colors the icons, in one place for the whole app. */
    @Composable
    fun Apply() {
        val light = onLight ?: (MaterialTheme.colorScheme.background.luminance() > 0.5f)
        val dimmed = pages.lastOrNull()?.dimmed == true
        val view = LocalView.current
        val window = LocalActivity.current?.window ?: return
        SideEffect {
            window.stripBehindButtons(!dimmed)
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = light
                isAppearanceLightNavigationBars = light
            }
        }
    }

    private class Page(val light: Boolean, val dimmed: Boolean)
}

/** The pale strip that Android lays behind its three buttons. It lies over the app, a [NightLayer] too, and would shine at night. */
internal fun Window.stripBehindButtons(shown: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) isNavigationBarContrastEnforced = shown
}

/** The same for the window of a sheet or a dialog, which has a strip of its own. */
@Composable
internal fun NoStripAtNight(window: Window?) {
    val dimmed = LocalNightLayer.current != NightLayer.None
    SideEffect { window?.stripBehindButtons(!dimmed) }
}

/** The window of the sheet or dialog this is called in; null outside of one. */
@Composable
internal fun dialogWindow(): Window? = (LocalView.current.parent as? DialogWindowProvider)?.window

val LocalBarIcons = staticCompositionLocalOf { BarIcons() }
