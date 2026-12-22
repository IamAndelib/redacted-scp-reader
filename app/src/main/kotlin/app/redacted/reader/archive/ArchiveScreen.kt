package app.redacted.reader.archive

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** The archive: the files opened last and the ten series. */
@Composable
fun ArchiveScreen(onSeries: (series: Int) -> Unit, onLast: () -> Unit, onQuery: () -> Unit, onOpen: OpenFile) =
    WithArchive { state, model ->
        ArchivePage(state.stacks, state.view, ArchiveActions(model::show, onSeries, onOpen, onQuery, onLast = onLast))
    }

/** One series of the archive. */
@Composable
fun SeriesScreen(series: Int, onBack: () -> Unit, onQuery: () -> Unit, onOpen: OpenFile) = WithArchive(series) { state, model ->
    SeriesPage(series, state.stacks, state.view, ArchiveActions(model::show, {}, onOpen, onQuery, onBack))
}

/** The files opened last. Once they are forgotten there is nothing left to show here. */
@Composable
fun LastOpenedScreen(onBack: () -> Unit, onQuery: () -> Unit, onOpen: OpenFile) = WithArchive { state, model ->
    val clear = {
        model.forgetOpened()
        onBack()
    }
    LastOpenedPage(state.stacks, state.view, ArchiveActions(model::show, {}, onOpen, onQuery, onBack, onClear = clear))
}

@Composable
private fun WithArchive(series: Int = 0, content: @Composable (state: ArchiveState, model: ArchiveViewModel) -> Unit) {
    val model = hiltViewModel<ArchiveViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(series) { model.look(series) }
    Surface(Modifier.fillMaxSize()) { state?.let { content(it, model) } }
}
