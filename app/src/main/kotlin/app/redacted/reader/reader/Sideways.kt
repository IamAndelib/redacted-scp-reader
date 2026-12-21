package app.redacted.reader.reader

import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints

/**
 * Where the room is taller than wide and [turned] is on, [content] is drawn a quarter turn round, to be seen with the
 * phone held sideways. The app itself is never turned: a phone whose rotation is locked would stay sideways after it,
 * and every turn builds the screen anew.
 */
@Composable
internal fun Sideways(turned: Boolean = true, content: @Composable () -> Unit) = Layout(content) { measurables, constraints ->
    val wide = constraints.maxWidth
    val high = constraints.maxHeight
    val turn = turned && high > wide
    val placeable = measurables.single().measure(if (turn) Constraints.fixed(high, wide) else Constraints.fixed(wide, high))
    layout(wide, high) {
        // Turned round its middle, with its top towards the phone's right edge, the way a phone turns to landscape.
        if (turn) placeable.placeWithLayer((wide - high) / 2, (high - wide) / 2) { rotationZ = 90f } else placeable.place(0, 0)
    }
}
