package app.redacted.reader.archive

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.redacted.reader.R
import app.redacted.reader.data.ArchiveView

/** Every joke file with a number, in the same views as the archive. */
@Composable
internal fun JokesPage(stacks: Stacks, view: ArchiveView, actions: ArchiveActions) {
    val files = stacks.jokes
    ArchiveFrame(
        stringResource(R.string.joke_files),
        view,
        actions,
        back = actions.onBack,
        pinned = { Remark(pluralStringResource(R.plurals.joke_count, files.size, files.size)) },
    ) { room -> allFiles(FileRun(files.size, { files[it].slug }) { files[it] }, view, room, titled = false, actions.onOpen) }
}
