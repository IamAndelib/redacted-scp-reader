package app.redacted.reader.reader

import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import app.redacted.reader.R

/** What a sheet holds, at the side of a low screen and as high as it. A tap beside it closes it, as Back does. */
@Composable
internal fun SidePanel(onClose: () -> Unit, scrim: Color, content: @Composable ColumnScope.() -> Unit) =
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // The page behind keeps its colors: only [scrim] darkens it.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val view = LocalView.current
        val light = MaterialTheme.colorScheme.surfaceContainerHigh.luminance() > 0.5f
        SideEffect {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            // The clock and the battery stand on the panel.
            window?.let { WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = light }
        }
        Box(Modifier.fillMaxSize()) {
            val close = stringResource(R.string.close)
            val beside = Modifier.testTag("beside-panel").semantics {
                contentDescription = close
                onClick {
                    onClose()
                    true
                }
            }
            Box(beside.fillMaxSize().background(scrim).pointerInput(onClose) { detectTapGestures { onClose() } })
            val shown = remember { MutableTransitionState(false).apply { targetState = true } }
            AnimatedVisibility(shown, Modifier.align(Alignment.CenterEnd), enter = slideInHorizontally { it }) {
                Surface(
                    // Its own taps are not beside it.
                    Modifier.fillMaxHeight().widthIn(max = 380.dp).testTag("side-panel").pointerInput(Unit) { detectTapGestures {} },
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    val sides = WindowInsetsSides.Vertical + WindowInsetsSides.End
                    Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(sides)), content = content)
                }
            }
        }
    }
