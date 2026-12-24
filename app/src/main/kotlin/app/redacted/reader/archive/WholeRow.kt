package app.redacted.reader.archive

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset

/**
 * Lets a row reach over the margins of its page [by] this much on both sides, as a rule to the edges of the screen, so that
 * a touch lights up more than what the row holds. That gets as much padding and stays in line with the rest of the page.
 */
internal fun Modifier.overMargins(by: Dp = Side): Modifier = layout { measurable, constraints ->
    val margin = by.roundToPx()
    val row = measurable.measure(constraints.offset(horizontal = 2 * margin))
    layout(row.width - 2 * margin, row.height) { row.place(-margin, 0) }
}
