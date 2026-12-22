package app.redacted.reader.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.redacted.reader.archive.StackSource
import app.redacted.reader.archive.Stacks
import app.redacted.reader.data.LogEntry
import app.redacted.reader.data.ReadingRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What was read, and what the archive knows of those files. */
data class RecordState(val stacks: Stacks, val log: List<LogEntry>) {
    /** The file to go on with: the last one that was started and isn't finished. */
    val unfinished: LogEntry? = log.find { it.progress?.isFinished == false }
}

/** For the Site page and the log. */
@HiltViewModel
class RecordViewModel @Inject constructor(private val source: StackSource, private val record: ReadingRecord) : ViewModel() {
    /** Null until it is read, so that nothing jumps. */
    val state: StateFlow<RecordState?> =
        combine(source.stacks, record.log, ::RecordState).stateIn(viewModelScope, SharingStarted.Lazily, null)

    init {
        // The files' titles come from the archive's lists.
        viewModelScope.launch { source.refresh() }
    }

    /** Clears the log, and with it every place that was kept. */
    fun forget() {
        viewModelScope.launch { record.forgetOpened() }
    }
}
