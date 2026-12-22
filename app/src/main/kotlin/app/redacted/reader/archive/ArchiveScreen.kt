package app.redacted.reader.archive

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.redacted.reader.data.ArchiveView

/** The archive: the files opened last and the ten series. */
@Composable
fun ArchiveScreen(onSeries: (series: Int) -> Unit, onQuery: () -> Unit, onOpen: (slug: String) -> Unit) = WithArchive { state, onView ->
    ArchivePage(state.stacks, state.view, ArchiveActions(onView, onSeries, onOpen, onQuery))
}

/** One series of the archive. */
@Composable
fun SeriesScreen(series: Int, onBack: () -> Unit, onQuery: () -> Unit, onOpen: (slug: String) -> Unit) =
    WithArchive(series) { state, onView ->
        SeriesPage(series, state.stacks, state.view, ArchiveActions(onView, {}, onOpen, onQuery, onBack))
    }

@Composable
private fun WithArchive(series: Int = 0, content: @Composable (state: ArchiveState, onView: (view: ArchiveView) -> Unit) -> Unit) {
    val model = hiltViewModel<ArchiveViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(series) { model.look(series) }
    Surface(Modifier.fillMaxSize()) { state?.let { content(it, model::show) } }
}
