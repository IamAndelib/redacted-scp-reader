package app.redacted.reader.archive

import app.redacted.reader.data.ArchiveSource
import app.redacted.reader.data.ReadingRecord
import app.redacted.reader.data.ShippedFacts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import javax.inject.Inject

/** The archive's files as they are known now, for every screen that names some. */
class StackSource @Inject constructor(private val archive: ArchiveSource, record: ReadingRecord, facts: ShippedFacts) {
    val stacks: Flow<Stacks> = combine(archive.files, record.opened) { files, opened ->
        // The first question reads the list that comes with the app, so it is asked here and not while drawing.
        facts.classOf(0)
        Stacks(files, opened, facts::classOf)
    }.flowOn(Dispatchers.Default)

    /** Reads the kept lists and brings newer ones, the one of the series [first] before the others. */
    suspend fun refresh(first: Int = 0) = archive.refresh(first)
}
