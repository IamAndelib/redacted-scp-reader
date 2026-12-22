package app.redacted.reader.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.redacted.reader.data.ArchiveView
import app.redacted.reader.model.hundredsIn
import app.redacted.reader.model.numberText

/** The thousand files of one [series], all of them or the hundred the reader picks. */
@Composable
internal fun SeriesPage(series: Int, stacks: Stacks, view: ArchiveView, actions: ArchiveActions) {
    val hundreds = hundredsIn(series)
    var picked by rememberSaveable { mutableStateOf<Int?>(null) }
    val pick = { index: Int -> picked = index.takeIf { it != picked } }
    // Another hundred or view starts at its top; coming back to the same one keeps the place.
    key(picked, view) {
        ArchiveFrame(seriesName(series), view, actions, back = true, pinned = { Hundreds(hundreds, picked, pick) }) {
            val chosen = picked
            if (chosen != null) {
                files(hundreds[chosen], stacks, view, actions.onOpen)
            } else {
                hundreds.forEachIndexed { index, numbers ->
                    wide("heading $index") { ShelfHeading(rangeText(numbers)) { pick(index) } }
                    if (view == ArchiveView.FOLDERS) {
                        wide("shelf $index") { NumberShelf(numbers, stacks, actions.onOpen) }
                    } else {
                        files(numbers, stacks, view, actions.onOpen)
                    }
                }
            }
        }
    }
}

private fun LazyGridScope.files(numbers: IntRange, stacks: Stacks, view: ArchiveView, onOpen: (slug: String) -> Unit) = items(
    numbers.count(),
    { numbers.first + it },
    span = if (view == ArchiveView.LIST) ({ GridItemSpan(maxLineSpan) }) else null,
) {
    val file = stacks.file(numbers.first + it)
    when (view) {
        ArchiveView.FOLDERS -> Box(Modifier.padding(vertical = 5.dp), Alignment.Center) { StackFolder(file, titled = false, onOpen) }
        ArchiveView.TABLE -> NumberCell(file, onOpen)
        ArchiveView.LIST -> FileRow(file, onOpen)
    }
}

/** Ten buttons in two rows. Tapped again, the picked one lets go and the whole series is back. */
@Composable
private fun Hundreds(hundreds: List<IntRange>, picked: Int?, onPick: (Int) -> Unit) = Column(
    Modifier.padding(top = 10.dp),
    Arrangement.spacedBy(7.dp),
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(4.dp)
    hundreds.withIndex().chunked(5).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            row.forEach { (index, numbers) ->
                val chosen = index == picked
                Box(
                    Modifier.weight(1f).height(42.dp).clip(shape)
                        .then(if (chosen) Modifier.background(colors.primary) else Modifier.border(1.dp, colors.outline, shape))
                        .selectable(chosen) { onPick(index) },
                    Alignment.Center,
                ) { CellText(numberText(numbers.first), if (chosen) colors.onPrimary else colors.onSurface) }
            }
        }
    }
}
