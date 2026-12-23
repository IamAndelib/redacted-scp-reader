package app.redacted.reader.archive

import app.redacted.reader.data.ArchiveSource
import app.redacted.reader.data.ListAnswer
import app.redacted.reader.data.ListSource
import app.redacted.reader.data.ReadingRecord
import app.redacted.reader.data.ShippedFacts
import app.redacted.reader.model.ListedFile
import app.redacted.reader.model.Proposal
import kotlinx.coroutines.flow.MutableStateFlow

/** An archive whose lists never come. */
internal object NoLists : ArchiveSource {
    override val files = MutableStateFlow(emptyMap<Int, ListedFile>())

    override suspend fun refresh(first: Int) = Unit
}

/** A list of the wiki that never comes by itself. */
internal class NoList<T> : ListSource<T> {
    override val entries = MutableStateFlow(emptyList<T>())

    override suspend fun refresh() = ListAnswer.OFFLINE
}

/** The archive's files with nothing but these lists. */
internal fun stackSource(
    record: ReadingRecord,
    archive: ArchiveSource = NoLists,
    proposals: ListSource<Proposal> = NoList(),
    jokes: ListSource<ListedFile> = NoList(),
) = StackSource(archive, proposals, jokes, record, ShippedFacts())
