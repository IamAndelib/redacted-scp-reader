package app.redacted.reader.reader

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope

/**
 * Taps only: a long touch selects, and `detectTapGestures` would count it as a tap when the finger lifts, or with an
 * `onLongPress` keep the rest of the touch for itself, so that the selection couldn't be dragged on.
 */
internal suspend fun PointerInputScope.detectShortTaps(onTap: (Offset) -> Unit) = awaitEachGesture {
    awaitFirstDown()
    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }?.let { onTap(it.position) }
}
