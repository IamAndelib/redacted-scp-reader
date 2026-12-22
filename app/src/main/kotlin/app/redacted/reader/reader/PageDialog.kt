package app.redacted.reader.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * A dialog over the whole screen that belongs to its page: what it remembers comes back with the page. A dialog's window
 * keeps that for itself otherwise, and it is lost when a link leads to another page.
 */
@Composable
internal fun PageDialog(onClose: () -> Unit, content: @Composable () -> Unit) {
    val page = LocalSaveableStateRegistry.current
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        CompositionLocalProvider(LocalSaveableStateRegistry provides page, content)
    }
}
