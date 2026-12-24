package app.redacted.reader.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/**
 * A dialog over the whole screen that belongs to its page: what it remembers comes back with the page. A dialog's window
 * keeps that for itself otherwise, and it is lost when a link leads to another page. The clock and the other signs of the
 * phone stand on [ground] and can be read there.
 *
 * It is as dark and as warm as the page is ([night]).
 *
 * Turned sideways, the page is shorter and may scroll the card out of the list that opened this: it stays while this is open.
 */
@Composable
internal fun PageDialog(onClose: () -> Unit, ground: Color, night: NightLayer = LocalNightLayer.current, content: @Composable () -> Unit) {
    val page = LocalSaveableStateRegistry.current
    val pins = LocalPinnableContainer.current
    DisposableEffect(pins) {
        val pin = pins?.pin()
        onDispose { pin?.release() }
    }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        val light = ground.luminance() > 0.5f
        val dimmed = LocalNightLayer.current != NightLayer()
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            window.stripBehindButtons(!dimmed)
            WindowCompat.getInsetsController(window, view).run {
                isAppearanceLightStatusBars = light
                isAppearanceLightNavigationBars = light
            }
        }
        CompositionLocalProvider(LocalSaveableStateRegistry provides page) {
            Box(Modifier.under(night), propagateMinConstraints = true) { content() }
        }
    }
}
