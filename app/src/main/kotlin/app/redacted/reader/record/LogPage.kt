package app.redacted.reader.record

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.redacted.reader.R
import app.redacted.reader.archive.FileRow
import app.redacted.reader.archive.OpenFile
import app.redacted.reader.archive.ScreenTitle
import app.redacted.reader.archive.Side
import app.redacted.reader.data.LogEntry
import app.redacted.reader.data.Progress
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.liesLow
import app.redacted.reader.reader.TextAction
import app.redacted.reader.reader.readingTime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date

/** Everything that was read, by day. */
@Composable
fun LogScreen(onOpen: OpenFile) {
    val model = hiltViewModel<RecordViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    LogPage(state, LocalDate.now(), onOpen, model::forget)
}

/** [state] is null until it is known what was read. */
@Composable
internal fun LogPage(state: RecordState?, today: LocalDate, onOpen: OpenFile, onClear: () -> Unit) = Surface(Modifier.fillMaxSize()) {
    var asks by rememberSaveable { mutableStateOf(false) }
    val low = liesLow()
    val isEmpty = state?.log?.isEmpty()
    Column(Modifier.safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = Side, end = Side, top = if (low) 6.dp else 18.dp, bottom = 6.dp).heightIn(min = 48.dp),
            Arrangement.spacedBy(8.dp),
            Alignment.CenterVertically,
        ) {
            ScreenTitle(stringResource(R.string.log), Modifier.weight(1f))
            if (isEmpty == false) TextAction(stringResource(R.string.clear_history), { asks = true }, inLine = true)
        }
        if (isEmpty == true) Line(stringResource(R.string.log_empty), Modifier.padding(horizontal = Side, vertical = 14.dp))
        if (state != null) Days(state, today, onOpen)
    }
    if (asks) ClearQuestion({ asks = false }, onClear)
}

@Composable
private fun Days(state: RecordState, today: LocalDate, onOpen: OpenFile) {
    val days = remember(state.log) { state.log.groupBy { it.day() }.toList() }
    val clock = DateFormat.getTimeFormat(LocalContext.current)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Side, end = Side, bottom = 16.dp)) {
        days.forEach { (day, files) ->
            item("day $day") { Line(dayName(day, today), Modifier.padding(top = 18.dp, bottom = 2.dp).semantics { heading() }) }
            itemsIndexed(files, { _, file -> file.slug }) { index, entry ->
                FileRow(
                    state.stacks.file(entry.slug),
                    onOpen,
                    isLast = index == files.lastIndex,
                    time = entry.time?.let { clock.format(Date(it)) }.orEmpty(),
                    progress = entry.progress?.let { howFar(it) },
                )
            }
        }
    }
}

/** Null for a file opened before the app noted when. */
private fun LogEntry.day(): LocalDate? = time?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }

@Composable
private fun dayName(day: LocalDate?, today: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    return when (day) {
        null -> stringResource(R.string.earlier)

        today -> stringResource(R.string.today)

        today.minusDays(1) -> stringResource(R.string.yesterday)

        else -> {
            val parts = if (day.year == today.year) "dMMMM" else "dMMMMyyyy"
            day.format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, parts), locale)).uppercase(locale)
        }
    }
}

/** "Finished", how many of its pages were opened, or how long is left. */
@Composable
internal fun howFar(progress: Progress): String {
    val pages = progress.pages
    return when {
        progress.isFinished -> stringResource(R.string.finished)
        pages != null -> stringResource(R.string.pages_read, pages.opened, pages.all)
        else -> stringResource(R.string.minutes_left, readingTime(progress.minutesLeft))
    }
}

/** A short line in the archive's type, such as the name of a day. */
@Composable
internal fun Line(text: String, modifier: Modifier = Modifier) = Text(
    text,
    modifier,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontFamily = FactFont,
    fontSize = TextSize.FINE,
    lineHeight = 18.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 1.sp,
)
