package app.redacted.reader.data

import app.redacted.reader.parser.knownSounds
import app.redacted.reader.parser.ownFrames
import app.redacted.reader.parser.soundIn
import app.redacted.reader.parser.withSounds
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

/**
 * The sounds that pages play in frames, by the frame's address. That is made from what the frame holds, so a sound once
 * found stays right, and a frame that was looked into isn't asked for again.
 */
internal class FramedSounds {
    /** With [NONE] for a frame that holds something else. */
    private val known: MutableMap<String, String> = ConcurrentHashMap()

    /** The page [html] with the sounds of its frames, as far as the [wiki] gives them in time. */
    suspend fun bring(html: String, wiki: WikiClient): String {
        val new = ownFrames(html).filter { it !in known }.take(MOST)
        if (new.isNotEmpty()) {
            val few = Semaphore(SIDE_BY_SIDE)
            withTimeoutOrNull(PATIENCE) {
                coroutineScope {
                    new.map { frame ->
                        async { few.withPermit { wiki.frame(frame) }?.let { known[frame] = soundIn(it) ?: NONE } }
                    }.awaitAll()
                }
            }
        }
        return fill(html)
    }

    /** Remembers the sounds that a page kept on the phone has already. */
    fun learn(html: String) = known.putAll(knownSounds(html))

    /** The page with the sounds that are known. */
    fun fill(html: String): String {
        val sounds = ownFrames(html).associateWith { known[it] ?: NONE }
        return withSounds(html, sounds.filterValues { it != NONE })
    }

    private companion object {
        const val NONE = ""
        const val MOST = 40
        const val SIDE_BY_SIDE = 3

        /** The words come first: a sound that takes longer is there the next time. */
        val PATIENCE = 5.seconds
    }
}
