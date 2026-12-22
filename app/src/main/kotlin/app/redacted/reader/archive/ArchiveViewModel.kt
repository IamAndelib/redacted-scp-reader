package app.redacted.reader.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.redacted.reader.data.ArchiveView
import app.redacted.reader.data.ReadingRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the archive's screens show: null until it is known what was opened, so that nothing jumps. */
data class ArchiveState(val stacks: Stacks, val view: ArchiveView)

@HiltViewModel
class ArchiveViewModel @Inject constructor(private val source: StackSource, private val record: ReadingRecord) : ViewModel() {
    /** Goes on while a file covers the archive: a file added after the screen is back would lie out of sight, at the shelf's start. */
    val state: StateFlow<ArchiveState?> = combine(
        source.stacks,
        record.view,
        ::ArchiveState,
    ).stateIn(viewModelScope, SharingStarted.Lazily, null)

    /** The reader is looking at a series: its list comes before the others. */
    fun look(series: Int) {
        viewModelScope.launch { source.refresh(series) }
    }

    /** [then] comes once it is saved: leaving the page ends this model and whatever it still does. */
    fun forgetOpened(then: () -> Unit) {
        viewModelScope.launch {
            record.forgetOpened()
            then()
        }
    }

    fun show(view: ArchiveView) {
        viewModelScope.launch { record.show(view) }
    }
}
