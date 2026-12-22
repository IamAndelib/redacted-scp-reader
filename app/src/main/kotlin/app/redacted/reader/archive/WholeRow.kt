package app.redacted.reader.archive

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.offset

/**
 * Lets a row reach over the margins of its page, to the edges of the screen, so that a touch lights it up from side to
 * side. What the row holds gets [Side] as its padding and stays in line with the rest of the page.
 */
internal fun Modifier.overMargins(): Modifier = layout { measurable, constraints ->
    val margin = Side.roundToPx()
    val row = measurable.measure(constraints.offset(horizontal = 2 * margin))
    layout(row.width - 2 * margin, row.height) { row.place(-margin, 0) }
}
