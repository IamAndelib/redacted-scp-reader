package app.redacted.reader.record

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.TextSize

/** Asks before the app forgets what was read. */
@Composable
internal fun ClearQuestion(onKeep: () -> Unit, onClear: () -> Unit) = AlertDialog(
    onKeep,
    confirmButton = {
        TextButton({
            onKeep()
            onClear()
        }) { Text(stringResource(R.string.clear)) }
    },
    dismissButton = { TextButton(onKeep) { Text(stringResource(R.string.keep)) } },
    title = { Text(stringResource(R.string.clear_history_ask), fontSize = TextSize.STORY, lineHeight = 24.sp) },
    text = { Text(stringResource(R.string.clear_history_why)) },
)
