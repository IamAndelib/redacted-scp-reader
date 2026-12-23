package app.redacted.reader.archive

import app.redacted.reader.data.ArchiveSource
import app.redacted.reader.data.ProposalSource
import app.redacted.reader.data.ReadingRecord
import app.redacted.reader.data.ShippedFacts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The archive's files as they are known now, for every screen that names some. */
class StackSource @Inject constructor(
    private val archive: ArchiveSource,
    private val proposals: ProposalSource,
    record: ReadingRecord,
    facts: ShippedFacts,
) {
    val stacks: Flow<Stacks> = combine(archive.files, proposals.proposals, record.opened) { files, claims, opened ->
        // The first question reads the list that comes with the app, so it is asked here and not while drawing.
        facts.classOf(0)
        Stacks(files, opened, claims, facts::classOf)
    }.flowOn(Dispatchers.Default)

    /** Reads the kept lists and brings newer ones, the one of the series [first] before the others. */
    suspend fun refresh(first: Int = 0) = coroutineScope {
        launch { proposals.refresh() }
        archive.refresh(first)
    }
}
