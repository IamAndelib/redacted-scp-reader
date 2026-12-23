package app.redacted.reader.data

import app.redacted.reader.parser.foundIn
import app.redacted.reader.parser.knownFrames
import app.redacted.reader.parser.ownFrames
import app.redacted.reader.parser.withFound
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

/**
 * What the authors' own frames in pages hold, by the frame's address, empty for one the app can't show. The address
 * is made from what the frame holds, so what was once found stays right and isn't asked for again. [ask] gets a frame
 * from the wiki, null when it doesn't come.
 */
internal class FramedPages(private val ask: suspend (frame: String) -> String?) {
    private val known: MutableMap<String, String> = ConcurrentHashMap()

    /** The page [html] with what its frames hold, as far as the wiki gives them in time. */
    suspend fun bring(html: String): String {
        val new = unseen(html).filter { it !in known }.take(MOST)
        if (new.isNotEmpty()) {
            val few = Semaphore(SIDE_BY_SIDE)
            withTimeoutOrNull(PATIENCE) {
                coroutineScope {
                    new.map { frame -> async { few.withPermit { ask(frame) }?.let { known[frame] = foundIn(it) } } }.awaitAll()
                }
            }
        }
        return fill(html)
    }

    /** Remembers what was found for a page kept on the phone. What the app couldn't show is looked at again: a later version may. */
    fun learn(html: String) = known.putAll(knownFrames(html).filterValues { it.isNotEmpty() })

    /** The page with what is known of its frames. */
    fun fill(html: String): String = withFound(html, unseen(html).mapNotNull { at -> known[at]?.let { at to it } }.toMap())

    companion object {
        private const val MOST = 40
        private const val SIDE_BY_SIDE = 3

        /** A frame takes the wiki 2 to 8 seconds. What takes longer than this in all is there the next time. */
        private val PATIENCE = 60.seconds

        /** The frames of the page that nobody has looked into yet. */
        fun unseen(html: String): Set<String> = ownFrames(html) - knownFrames(html).keys
    }
}
