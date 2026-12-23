package app.redacted.reader.archive

import app.redacted.reader.data.ArchiveSource
import app.redacted.reader.data.ListAnswer
import app.redacted.reader.data.ProposalSource
import app.redacted.reader.model.ListedFile
import app.redacted.reader.model.Proposal
import kotlinx.coroutines.flow.MutableStateFlow

/** An archive whose lists never come. */
internal object NoLists : ArchiveSource {
    override val files = MutableStateFlow(emptyMap<Int, ListedFile>())

    override suspend fun refresh(first: Int) = Unit
}

/** Without a list of the files of 001. */
internal object NoProposals : ProposalSource {
    override val proposals = MutableStateFlow(emptyList<Proposal>())

    override suspend fun refresh() = ListAnswer.OFFLINE
}
