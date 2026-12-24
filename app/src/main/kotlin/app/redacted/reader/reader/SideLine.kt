package app.redacted.reader.reader

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** From the line beside a text to where its words start, the line included: little, as quotes lie in folders and in each other. */
internal val BesideLine = 12.dp

/** A thin line of this [width] down the side where the text starts, and the text a little away from it. */
internal fun Modifier.sideLine(color: Color, width: Dp): Modifier = drawBehind {
    val wide = width.toPx()
    val x = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - wide
    drawRect(color, Offset(x, 0f), Size(wide, size.height))
}.padding(start = BesideLine)
