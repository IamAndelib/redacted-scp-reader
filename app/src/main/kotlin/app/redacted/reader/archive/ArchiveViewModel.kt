package app.redacted.reader.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.redacted.reader.data.ArchiveSource
import app.redacted.reader.data.ArchiveView
import app.redacted.reader.data.ReadingRecord
import app.redacted.reader.data.ShippedFacts
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the archive's screens show: null until it is known what was opened, so that nothing jumps. */
data class ArchiveState(val stacks: Stacks, val view: ArchiveView)

@HiltViewModel
class ArchiveViewModel @Inject constructor(private val archive: ArchiveSource, private val record: ReadingRecord, facts: ShippedFacts) :
    ViewModel() {
    val state: StateFlow<ArchiveState?> = combine(archive.files, record.opened, record.view) { files, opened, view ->
        // The first question reads the list that comes with the app, so it is asked here and not while drawing.
        facts.classOf(0)
        ArchiveState(Stacks(files, opened, facts::classOf), view)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STAYS), null)

    /** The reader is looking at a series: its list comes before the others. */
    fun look(series: Int) {
        viewModelScope.launch { archive.refresh(series) }
    }

    fun show(view: ArchiveView) {
        viewModelScope.launch { record.show(view) }
    }

    private companion object {
        /** Long enough for turning the phone. */
        const val STAYS = 5_000L
    }
}
