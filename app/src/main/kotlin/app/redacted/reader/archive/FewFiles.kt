package app.redacted.reader.archive

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import app.redacted.reader.R
import app.redacted.reader.afterTouch
import app.redacted.reader.data.ArchiveView
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.reader.LINK_SIDE

/** How many files fit beside each other, and whether the screen lies low. */
internal data class Room(val columns: Int, val isLow: Boolean)

/** Files in the table or the list, one after the other. */
internal class FileRun(val count: Int, val key: (Int) -> Any, val file: (Int) -> StackFile)

/** The first files of a [run]: some rows of the table with "All" in the last place, or [lines] of the list and a link. */
internal fun LazyGridScope.fewFiles(
    run: FileRun,
    view: ArchiveView,
    room: Room,
    lines: Int,
    onOpen: OpenFile,
    onAll: () -> Unit,
    name: @Composable () -> String,
) {
    val all = "all ${run.key(0)}"
    if (view == ArchiveView.TABLE) {
        val places = room.columns * if (room.isLow) 2 else 3
        val fits = run.count <= places
        items(if (fits) run.count else places - 1, run.key) { NumberCell(run.file(it), onOpen) }
        if (!fits) item(all) { AllCell(name(), onAll) }
    } else {
        val places = if (room.columns == 1) lines else room.columns * 3
        val shown = minOf(run.count, places)
        val fits = run.count <= places
        items(shown, run.key) { FileRow(run.file(it), onOpen, isLast = fits && isInLastRow(it, shown, room.columns)) }
        if (!fits) wide(all) { Row(Modifier.offset(x = -LINK_SIDE)) { ShowAll(name(), onAll) } }
    }
}

/** Every file of a [run]; as folders, [titled] ones have their names on them. */
internal fun LazyGridScope.allFiles(run: FileRun, view: ArchiveView, room: Room, titled: Boolean, onOpen: OpenFile) =
    items(run.count, run.key) {
        val file = run.file(it)
        when (view) {
            ArchiveView.FOLDERS -> Box(Modifier.padding(vertical = 5.dp), spread(it % room.columns, room.columns)) {
                StackFolder(file, titled, onOpen)
            }

            ArchiveView.TABLE -> NumberCell(file, onOpen)

            ArchiveView.LIST -> FileRow(file, onOpen, isLast = isInLastRow(it, run.count, room.columns))
        }
    }

/** The first folder of a row stands at the left margin, the last at the right one, the others evenly between. */
private fun spread(column: Int, columns: Int) = BiasAlignment(if (columns == 1) -1f else 2f * column / (columns - 1) - 1f, 0f)

/** Whether the file at [index] of [count] stands in the last row, where no line follows. */
internal fun isInLastRow(index: Int, count: Int, columns: Int) = index / columns == (count - 1) / columns

/** As large as a number's cell, and leads to all of them. */
@Composable
private fun AllCell(name: String, onAll: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val said = stringResource(R.string.show_whole_of, name)
    Row(
        Modifier.clip(Corners).clickable(onClick = afterTouch(onAll)).clearAndSetSemantics {
            contentDescription = said
            role = Role.Button
        }.fillMaxWidth().height(CellHeight * folderScale()).border(1.dp, colors.outline, Corners),
        Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f, fill = false)) { CellText(stringResource(R.string.whole), colors.primary) }
        Glyph(Glyphs.NEXT, null, size = 11.dp, color = colors.primary)
    }
}
