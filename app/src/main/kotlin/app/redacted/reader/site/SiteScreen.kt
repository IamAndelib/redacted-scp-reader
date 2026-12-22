package app.redacted.reader.site

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.redacted.reader.R
import app.redacted.reader.archive.OpenFile
import app.redacted.reader.archive.ScreenTitle
import app.redacted.reader.archive.Shelf
import app.redacted.reader.archive.ShelfHeading
import app.redacted.reader.archive.Side
import app.redacted.reader.liesLow
import app.redacted.reader.query.QueryBar
import app.redacted.reader.record.Line
import app.redacted.reader.record.RecordState
import app.redacted.reader.record.RecordViewModel

/** The first page: the file to go on with, and the ones opened last. */
@Composable
fun SiteScreen(onLast: () -> Unit, onQuery: () -> Unit, onResume: (slug: String) -> Unit, onOpen: OpenFile) {
    val state by hiltViewModel<RecordViewModel>().state.collectAsStateWithLifecycle()
    SitePage(state, onLast, onQuery, onResume, onOpen)
}

/** [state] is null until it is known what was read. On a low screen the query moves up beside the name, as in the archive. */
@Composable
internal fun SitePage(state: RecordState?, onLast: () -> Unit, onQuery: () -> Unit, onResume: (slug: String) -> Unit, onOpen: OpenFile) =
    Surface(Modifier.fillMaxSize()) {
        val low = liesLow()
        Column(Modifier.safeDrawingPadding().padding(start = Side, end = Side, top = if (low) 6.dp else 18.dp, bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.spacedBy(18.dp), Alignment.CenterVertically) {
                ScreenTitle(
                    stringResource(R.string.app_name),
                    if (low) Modifier.widthIn(max = 240.dp) else Modifier.weight(1f),
                    if (low) 21.sp else 25.sp,
                )
                if (low) QueryBar(onQuery, Modifier.weight(1f))
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { state?.let { Files(it, onLast, onResume, onOpen) } }
            if (!low) QueryBar(onQuery)
        }
    }

@Composable
private fun Files(state: RecordState, onLast: () -> Unit, onResume: (slug: String) -> Unit, onOpen: OpenFile) {
    if (state.log.isEmpty()) {
        Line(stringResource(R.string.no_file_open), Modifier.padding(top = 20.dp, bottom = 4.dp))
        Text(stringResource(R.string.no_file_open_why), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val unfinished = state.unfinished
    if (unfinished != null) {
        ResumeCard(state.stacks.file(unfinished.slug), unfinished, Modifier.padding(top = 14.dp, bottom = 14.dp)) {
            onResume(unfinished.slug)
        }
    }
    val last = state.stacks.last.filter { it.slug != unfinished?.slug }
    if (last.isEmpty()) return
    val name = stringResource(R.string.last_opened)
    ShelfHeading(name, state.stacks.last.size.toString(), onLast)
    Shelf(last.size, { last[it].slug }, titled = true, onOpen, name, onLast) { last[it] }
}
