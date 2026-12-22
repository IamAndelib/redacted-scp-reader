package app.redacted.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import kotlinx.coroutines.launch

/** As long as a ripple takes to be fully there. */
private const val SEEN_MILLIS = 100

/**
 * [action], a moment after the touch. For what replaces the very place that was touched: in a list a quick tap lights up
 * only as the finger lifts, and without the moment the place would be gone before it did. More taps meanwhile count as one.
 */
@Composable
internal fun afterTouch(action: () -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(action)
    var waits by remember { mutableStateOf(false) }
    return {
        if (!waits) {
            waits = true
            scope.launch {
                val start = withFrameMillis { it }
                while (withFrameMillis { it } - start < SEEN_MILLIS) Unit
                waits = false
                current()
            }
        }
    }
}
