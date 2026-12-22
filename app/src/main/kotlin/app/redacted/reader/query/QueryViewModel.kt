package app.redacted.reader.query

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.redacted.reader.archive.Stacks
import app.redacted.reader.data.ArchiveSource
import app.redacted.reader.data.ReadingRecord
import app.redacted.reader.data.ShippedFacts
import app.redacted.reader.model.FileSearch
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Looks files up as the reader types, on the phone. */
@HiltViewModel
class QueryViewModel @Inject constructor(private val archive: ArchiveSource, private val record: ReadingRecord, facts: ShippedFacts) :
    ViewModel() {
    private val typed = MutableStateFlow("")

    /** Words the wiki's lists changed under are looked up again. */
    private val search = archive.files.map { FileSearch(it.values) to it.isNotEmpty() }
    private val stacks = combine(archive.files, record.opened) { files, opened -> Stacks(files, opened, facts::classOf) }

    val state: StateFlow<QueryState?> = combine(typed, search, stacks, record.queries) {
            typed,
            (search, hasTitles),
            stacks,
            last,
        ->
        val found = search.find(typed)
        QueryState(found.exact?.let(stacks::file), found.files.map { stacks.file(it.number) }, found.readAs, last, hasTitles, asked = typed)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STAYS), null)

    init {
        viewModelScope.launch { archive.refresh() }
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

    private companion object {
        const val STAYS = 5_000L
    }
}
