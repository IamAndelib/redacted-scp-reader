package app.redacted.reader.archive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.data.ArchiveView
import app.redacted.reader.reader.TextAction

/** Every file the app remembers as opened, newest first, and the way to make it forget them. */
@Composable
internal fun LastOpenedPage(stacks: Stacks, view: ArchiveView, actions: ArchiveActions) {
    var asks by rememberSaveable { mutableStateOf(false) }
    // A cell has only room for a number.
    val files = if (view == ArchiveView.TABLE) stacks.last.filter { it.number != null } else stacks.last
    ArchiveFrame(stringResource(R.string.last_opened), view, actions, back = actions.onBack, folder = 104.dp) { room ->
        wide("count") {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Detail(pluralStringResource(R.plurals.files, files.size, files.size))
                TextAction(stringResource(R.string.clear_history), { asks = true }, inLine = true)
            }
        }
        allFiles(FileRun(files.size, { files[it].slug }) { files[it] }, view, room, titled = true, actions.onOpen)
    }
    if (asks) ClearQuestion({ asks = false }, actions.onClear)
}

@Composable
private fun ClearQuestion(onKeep: () -> Unit, onClear: () -> Unit) = AlertDialog(
    onKeep,
    confirmButton = {
        TextButton({
            onKeep()
            onClear()
        }) { Text(stringResource(R.string.clear)) }
    },
    dismissButton = { TextButton(onKeep) { Text(stringResource(R.string.keep)) } },
    title = { Text(stringResource(R.string.clear_history_ask), fontSize = 18.sp, lineHeight = 24.sp) },
    text = { Text(stringResource(R.string.clear_history_why)) },
)
