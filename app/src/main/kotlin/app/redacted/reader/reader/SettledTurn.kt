package app.redacted.reader.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/** Android turns the page within about 0.4 s of laying it out anew. */
private const val TURN_MS = 500L

/**
 * Whether the phone has come to rest since [low] last changed; true at once for what has just been opened.
 *
 * A window that comes while Android still turns the screen can stay hidden: it counts as shown, gets no key, and the app is
 * said not to answer (Android 15, about 1 turn in 100). What changes its window with the turn waits for this.
 */
@Composable
internal fun hasSettled(low: Boolean): Boolean {
    var settled by remember { mutableStateOf<Boolean?>(low) }
    LaunchedEffect(low) {
        if (settled != low) {
            settled = null
            delay(TURN_MS)
            settled = low
        }
    }
    return settled == low
}
