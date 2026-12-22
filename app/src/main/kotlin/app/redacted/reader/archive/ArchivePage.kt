package app.redacted.reader.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.data.ArchiveView
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.TitleFont
import app.redacted.reader.model.numberText
import app.redacted.reader.model.numbersIn

/** The wiki numbers its series in Roman numerals. */
private val Roman = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")

@Composable
internal fun seriesName(series: Int): String = stringResource(R.string.series_name, Roman[series])

@Composable
internal fun rangeText(numbers: IntRange): String =
    stringResource(R.string.number_range, numberText(numbers.first), numberText(numbers.last))

/** The files opened last, and the ten series. */
@Composable
internal fun ArchivePage(stacks: Stacks, view: ArchiveView, actions: ArchiveActions) =
    ArchiveFrame(stringResource(R.string.tab_archive), view, actions) { room ->
        // A cell has only room for a number.
        val last = if (view == ArchiveView.TABLE) stacks.last.filter { it.number != null } else stacks.last
        if (last.isNotEmpty()) lastOpened(last, view, room, actions)
        when (view) {
            ArchiveView.FOLDERS -> repeat(Roman.size) { series -> wide("series $series") { SeriesShelf(series, stacks, actions) } }

            ArchiveView.TABLE -> Roman.indices.chunked(tilesBeside(room)).forEach { pair ->
                wide("series ${pair.first()}") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { SeriesTile(it, Modifier.weight(1f)) { actions.onSeries(it) } }
                    }
                }
            }

            ArchiveView.LIST -> repeat(Roman.size) { series -> wide("series $series") { SeriesRow(series) { actions.onSeries(series) } } }
        }
    }

/** In the same view as the rest, and no more of it than leaves the series in sight. */
private fun LazyGridScope.lastOpened(files: List<StackFile>, view: ArchiveView, room: Room, actions: ArchiveActions) {
    wide("last opened") { ShelfHeading(stringResource(R.string.last_opened), files.size.toString(), actions.onLast) }
    if (view == ArchiveView.FOLDERS) {
        wide("last shelf") {
            Shelf(files.size, {
                files[it].slug
            }, titled = true, actions.onOpen, stringResource(R.string.last_opened), actions.onLast) { files[it] }
        }
    } else {
        val run = FileRun(files.size, { files[it].slug }) { files[it] }
        fewFiles(run, view, room, lines = 3, actions.onOpen, actions.onLast) { stringResource(R.string.last_opened) }
    }
    wide("line") { HorizontalDivider(Modifier.padding(top = 14.dp, bottom = 6.dp)) }
}

@Composable
private fun SeriesShelf(series: Int, stacks: Stacks, actions: ArchiveActions) = Column {
    ShelfHeading(seriesName(series), rangeText(numbersIn(series))) { actions.onSeries(series) }
    NumberShelf(numbersIn(series), stacks, actions.onOpen, seriesName(series)) { actions.onSeries(series) }
}

/** The first folders of some numbers, each with nothing but its number, and the way to all of them. */
@Composable
internal fun NumberShelf(numbers: IntRange, stacks: Stacks, onOpen: OpenFile, name: String, onAll: () -> Unit) =
    Shelf(numbers.count(), { numbers.first + it }, titled = false, onOpen, name, onAll) { stacks.file(numbers.first + it) }

/** Five on a low screen with the width for it. A row then holds ten numbers and more. */
private fun tilesBeside(room: Room) = if (room.isLow && room.columns > 10) 5 else 2

@Composable
private fun SeriesTile(series: Int, modifier: Modifier, onOpen: () -> Unit) {
    val name = seriesName(series)
    Column(
        modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(role = Role.Button, onClick = onOpen).clearAndSetSemantics { text = AnnotatedString(name) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(Roman[series], fontFamily = TitleFont, fontSize = 20.sp, lineHeight = 24.sp)
        Detail(rangeText(numbersIn(series)))
    }
}

@Composable
private fun SeriesRow(series: Int, onOpen: () -> Unit) = Column {
    val row = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onOpen)
    Row(row.fillMaxWidth().heightIn(min = 56.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text(seriesName(series), fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Detail(rangeText(numbersIn(series)))
        Glyph(Glyphs.NEXT, null, size = 16.dp, color = MaterialTheme.colorScheme.primary)
    }
    HorizontalDivider()
}
