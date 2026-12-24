package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import app.redacted.reader.designsystem.Rounding

/** A sheet that comes up from below over the page, as dark and as warm as the page is ([night]). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LowSheet(
    onClose: () -> Unit,
    state: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ground: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    scrim: Color = BottomSheetDefaults.ScrimColor,
    night: NightLayer = LocalNightLayer.current,
    content: @Composable ColumnScope.() -> Unit,
) = ModalBottomSheet(
    onClose,
    sheetState = state,
    shape = Rounding.Sheet,
    containerColor = ground,
    contentColor = MaterialTheme.colorScheme.onSurface,
    scrimColor = scrim,
    dragHandle = null,
    contentWindowInsets = { WindowInsets() },
) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    val dimmed = LocalNightLayer.current != NightLayer()
    SideEffect { window?.stripBehindButtons(!dimmed) }
    // On the inside: a modifier of the sheet itself is measured where the sheet was before it came up, and a clip there
    // takes the touches away. The room for the phone's own bar lies under the layer too.
    val bars = BottomSheetDefaults.modalWindowInsets
    Column(Modifier.under(night).windowInsetsPadding(bars), content = content)
}
