package app.redacted.reader.archive

import app.redacted.reader.data.ArchiveSource
import app.redacted.reader.data.ListSource
import app.redacted.reader.data.ReadingRecord
import app.redacted.reader.data.ShippedFacts
import app.redacted.reader.model.FileSearch
import app.redacted.reader.model.ListedFile
import app.redacted.reader.model.Proposal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What looks files up, and whether it knows titles yet: until the first of the wiki's lists has come only numbers are found. */
class TitleSearch(val files: FileSearch, val hasTitles: Boolean)

/** The archive's files as they are known now, for every screen that names some. */
class StackSource @Inject constructor(
    private val archive: ArchiveSource,
    private val proposals: ListSource<Proposal>,
    private val jokes: ListSource<ListedFile>,
    record: ReadingRecord,
    facts: ShippedFacts,
) {
    val stacks: Flow<Stacks> = combine(archive.files, proposals.entries, jokes.entries, record.opened) { files, claims, jokes, opened ->
        // The first question reads the list that comes with the app, so it is asked here and not while drawing.
        facts.classOf(0)
        Stacks(files, opened, claims, jokes, facts::classOf)
    }.flowOn(Dispatchers.Default)

    val search: Flow<TitleSearch> = combine(archive.files, proposals.entries, jokes.entries) { files, claims, jokes ->
        TitleSearch(FileSearch(files.values, jokes, claims.map { ListedFile(Stacks.ONE, it.title, slug = it.slug) }), files.isNotEmpty())
    }.flowOn(Dispatchers.Default)

    /** Reads the kept lists and brings newer ones, the one of the series [first] before the others. */
    suspend fun refresh(first: Int = 0) = coroutineScope {
        launch { proposals.refresh() }
        launch { jokes.refresh() }
        archive.refresh(first)
    }
}
