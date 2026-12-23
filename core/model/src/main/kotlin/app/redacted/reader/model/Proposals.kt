package app.redacted.reader.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer

/** The one number that is many files: its address leads to the list of them. */
const val PROPOSALS = "scp-001"

/** One of the files that all claim the number 001. The wiki lists them by the [series], counted from 0, they were written in. */
@Serializable
data class Proposal(val slug: String, val title: String, val codeName: String, val series: Int)

private val Proposals = ListSerializer(Proposal.serializer())

/** The list as it is kept on the phone. */
fun proposalsToJson(proposals: List<Proposal>): String = ArticleJson.encodeToString(Proposals, proposals)

/** The kept list, null when it is damaged. */
fun proposalsFromJson(json: String): List<Proposal>? = try {
    ArticleJson.decodeFromString(Proposals, json)
} catch (_: SerializationException) {
    null
}
