package app.redacted.reader.archive

import app.redacted.reader.data.ArchiveSource
import app.redacted.reader.model.ListedFile
import kotlinx.coroutines.flow.MutableStateFlow

/** An archive whose lists never come. */
internal object NoLists : ArchiveSource {
    override val files = MutableStateFlow(emptyMap<Int, ListedFile>())

    override suspend fun refresh(first: Int) = Unit
}
