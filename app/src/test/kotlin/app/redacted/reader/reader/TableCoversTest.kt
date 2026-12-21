package app.redacted.reader.reader

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.TableCell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What stays in place covers what slides under it, from the frame's own edge; a row line never cuts a cell. Made-up words. */
class TableCoversTest : ScreenTest() {
    private var line = 0
    private var ground = 0

    private fun cell(text: String, header: Boolean = false, rows: Int = 1) = TableCell(listOf(Block.Paragraph(words(text))), header, rowSpan = rows)

    private val big = Block.Table(
        listOf(listOf(cell("Room", true)) + (1..8).map { cell("Column number $it", true) }) +
            (1..20).map { r -> listOf(cell("Room $r")) + (1..8).map { cell("Cell $it of row $r") } },
    )

    private fun show(table: Block.Table, pan: Boolean) = screen.setContent {
        RedactedTheme {
            line = MaterialTheme.colorScheme.outlineVariant.toArgb()
            ground = MaterialTheme.colorScheme.surfaceContainerLow.toArgb()
            if (pan) {
                Box(Modifier.size(360.dp, 420.dp)) {
                    TableView(table, actions(), pan = true)
                }
            } else {
                Column(Modifier.width(360.dp)) { TableView(table, actions()) }
            }
        }
    }

    private fun picture(): Bitmap = screen.onNodeWithTag("table").captureToImage().asAndroidBitmap()

    private fun px(value: Dp) = with(screen.density) { value.roundToPx() }

    @Test
    fun `the frozen heading covers what scrolls under it, from the frame's top edge, and no row line crosses it`() {
        show(big, pan = true)
        // Up by a part of a row, so a row's line and words would lie under the heading.
        screen.onNodeWithTag("table").performTouchInput { swipe(Offset(centerX, centerY), Offset(centerX, centerY - 97f), 300) }
        screen.waitForIdle()
        val table = screen.onNodeWithTag("table").getBoundsInRoot()
        val heading = screen.onNodeWithText("Column number 2").getBoundsInRoot()
        val image = picture()
        val bottom = px(heading.bottom - table.top) - px(2.dp)
        val seen = mutableSetOf<Int>()
        // Across the heading row and the strip above it, in the room right of the heading's words.
        val x = px(heading.right - table.left) - px(3.dp)
        for (y in 0 until bottom) seen += image.getPixel(x, y)
        assertTrue("a line in the heading: ${seen.map(Integer::toHexString)}", line !in seen)
        assertEquals("only the heading's ground above its words: ${seen.map(Integer::toHexString)}", setOf(ground), seen)
    }

    @Test
    fun `a row line stops at a cell that spans both rows`() {
        val table = Block.Table(
            listOf(
                listOf(cell("Lamp", rows = 2), cell("Hums")),
                listOf(cell("Stops")),
                listOf(cell("Door"), cell("Shut")),
            ),
        )
        show(table, pan = false)
        val frame = screen.onNodeWithTag("table").getBoundsInRoot()
        val lamp = screen.onNodeWithText("Lamp").getBoundsInRoot()
        val stops = screen.onNodeWithText("Stops").getBoundsInRoot()
        val image = picture()
        // Where the line between the first two rows runs: in the second column it is there, across the spanning cell not.
        val y = (px(stops.top - frame.top) - 1..px(stops.top - frame.top) + 1)
        val beside = y.map { image.getPixel(px(stops.right - frame.left) - px(4.dp), it) }
        val across = y.map { image.getPixel(px(lamp.right - frame.left) - px(4.dp), it) }
        assertTrue("no line beside: ${beside.map(Integer::toHexString)}", line in beside)
        assertTrue("a line across the spanning cell: ${across.map(Integer::toHexString)}", line !in across)
        assertNotEquals(beside, across)
    }

    @Test
    fun `a cell spanning rows that slides under the staying row names doesn't cut their line`() {
        val rows = (1..6).map { r ->
            listOf(cell("Room $r")) +
                (
                    if (r == 1) {
                        listOf(cell("Long", rows = 2))
                    } else if (r == 2) {
                        emptyList()
                    } else {
                        listOf(cell("Short $r"))
                    }
                    ) +
                (2..8).map { cell("Cell $it of row $r") }
        }
        show(Block.Table(listOf(listOf(cell("Room", true)) + (1..8).map { cell("Column number $it", true) }) + rows), pan = true)
        screen.onNodeWithTag("table").performTouchInput { swipe(Offset(centerX, centerY), Offset(centerX - 200f, centerY), 300) }
        screen.waitForIdle()
        val frame = screen.onNodeWithTag("table").getBoundsInRoot()
        val first = screen.onNodeWithText("Room 1").getBoundsInRoot()
        val second = screen.onNodeWithText("Room 2").getBoundsInRoot()
        assertTrue("the second column slid under the row names", screen.onNodeWithText("Long").getBoundsInRoot().left < first.right)
        val image = picture()
        val x = px(first.right - frame.left) - px(2.dp)
        val edge = px(second.top - frame.top)
        val between = (edge - 2..edge + 2).map { image.getPixel(x, it) }
        assertTrue("no line between the row names: ${between.map(Integer::toHexString)}", line in between)
    }
}
