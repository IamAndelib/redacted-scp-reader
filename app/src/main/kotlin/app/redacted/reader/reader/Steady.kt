package app.redacted.reader.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/** What to show [now], and whether it was held back first ([waited]): then a loader needs no quiet moment of its own. */
internal class Steady<T>(val now: T, val waited: Boolean)

/**
 * Keeps what was shown before a wait for [QUIET_MS] more, so an answer that comes at once changes nothing on the way:
 * Retry without a connection would blink. [now] is a passing state while [waiting] and an answer otherwise; an answer
 * shows at once. With another [about] (another file) nothing is kept.
 */
@Composable
internal fun <T> steady(now: T, waiting: Boolean, about: Any? = Unit): Steady<T> {
    val answer = remember(about) { Answer<T>() }
    var due by remember(about, waiting) { mutableStateOf(false) }
    if (waiting) {
        LaunchedEffect(about) {
            delay(QUIET_MS)
            due = true
        }
    }
    SideEffect { if (!waiting) answer.last = Steady(now, waited = false) }
    val last = answer.last
    return if (waiting && last != null && !due) last else Steady(now, waited = waiting && last != null)
}

/** The last answer shown. */
private class Answer<T> {
    var last: Steady<T>? = null
}

/** The state of a file, held [steady] while it is fetched again. */
@Composable
internal fun ReaderState.steady(about: Any? = Unit) = steady(this, waiting = this is ReaderState.Loading, about)
