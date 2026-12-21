package app.redacted.reader.room

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import app.redacted.reader.designsystem.ViewerGround

/** Faint lines across a picture, as on a monitor: the viewing room's stage and a video's card. */
internal fun Modifier.scanLines() = drawWithContent {
    drawContent()
    val gap = 3.dp.toPx()
    var y = 0f
    while (y < size.height) {
        drawLine(ViewerGround.copy(alpha = 0.12f), Offset(0f, y), Offset(size.width, y), 1f)
        y += gap
    }
}
