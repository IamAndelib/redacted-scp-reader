package app.redacted.reader.data

import app.redacted.reader.model.PROPOSALS
import app.redacted.reader.model.Proposal
import app.redacted.reader.model.proposalsFromJson
import app.redacted.reader.model.proposalsToJson
import app.redacted.reader.parser.proposalList
import kotlinx.coroutines.flow.StateFlow

/** The files that claim the number 001, for the screens. */
interface ProposalSource {
    /** In the wiki's order. Empty until the list has come. */
    val proposals: StateFlow<List<Proposal>>

    /** Brings the list if it is missing or older than a day. */
    suspend fun refresh(): ListAnswer
}

internal class ProposalLists(private val list: KeptList<Proposal>) : ProposalSource {
    override val proposals = list.entries

    override suspend fun refresh() = list.refresh()

    companion object {
        /** The wiki has 64. */
        private const val FEWEST = 40
        val form = ListForm(PROPOSALS, FEWEST, ::proposalList, ::proposalsToJson, ::proposalsFromJson)
    }
}
