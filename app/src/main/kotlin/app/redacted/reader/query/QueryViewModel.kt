package app.redacted.reader.query

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.redacted.reader.archive.StackSource
import app.redacted.reader.data.ReadingRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Looks files up as the reader types, on the phone. */
@HiltViewModel
class QueryViewModel @Inject constructor(private val source: StackSource, private val record: ReadingRecord) : ViewModel() {
    private val typed = MutableStateFlow("")

    /** Words the wiki's lists changed under are looked up again. It goes on while a file covers the query: reading all titles again would take a moment on the way back. */
    val state: StateFlow<QueryState?> = combine(typed, source.search, source.stacks, record.queries) {
            typed,
            search,
            stacks,
            last,
        ->
        val found = search.files.find(typed)
        QueryState(
            found.exact?.let(stacks::file),
            found.files.map {
                stacks.file(it.slug)
            },
            found.readAs,
            last,
            search.hasTitles,
            asked = typed,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Lazily, null)

    init {
        viewModelScope.launch { source.refresh() }
    }

    fun type(words: String) {
        typed.value = words
    }

    /** The query led to a file, so it is worth keeping. */
    fun opened() {
        viewModelScope.launch { record.asked(typed.value) }
    }

    fun forget(query: String) {
        viewModelScope.launch { record.forget(query) }
    }

    fun forgetAll() {
        viewModelScope.launch { record.forgetQueries() }
    }
}
