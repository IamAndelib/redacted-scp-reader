package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEachIndexed
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.model.TableCell
import app.redacted.reader.model.plainText
import kotlin.math.max

private val CellText = TextStyle(fontSize = 15.sp, lineHeight = 21.sp)
private val HeaderText = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
private val Number = Regex("""[−\-+±~≈<>]?\s?[\d.,:/%°×x\s]*\d[\d.,:/%°]*\s?\p{L}{0,3}|[—–\-?]+|N/A|n/a""")
private val NarrowestColumn = 48.dp
private val WidestColumn = 260.dp
private val PictureColumn = 200.dp
private val CellPadding = 8.dp

/** Wider than any real cell; a layout can't measure much wider. */
private const val WIDEST_CELL = 100_000

/** Where each cell of a table sits, once spans are taken into account. */
internal class Grid(table: Block.Table) {
    class Place(val cell: TableCell, val row: Int, val column: Int, val rows: Int, val columns: Int)

    val places: List<Place>
    val rows = table.rows.size
    val columns: Int

    init {
        // A page can say a cell spans a thousand columns: it spans the table's own columns at most.
        val most = table.rows.maxOfOrNull { it.size } ?: 0
        val own = (table.rows.maxOfOrNull { row -> row.sumOf { it.columnSpan.coerceIn(1, max(most, 1)) } } ?: 0).coerceAtMost(most * 2)
        val taken = mutableSetOf<Pair<Int, Int>>()
        places = table.rows.flatMapIndexed { r, row ->
            var c = 0
            row.map { cell ->
                while (r to c in taken) c++
                val rows = cell.rowSpan.coerceIn(1, table.rows.size - r)
                val columns = cell.columnSpan.coerceIn(1, max(1, own - c))
                val place = Place(cell, r, c, rows, columns)
                for (dr in 0 until rows) for (dc in 0 until columns) taken += (r + dr) to (c + dc)
                c += columns
                place
            }
        }
        columns = places.maxOfOrNull { it.column + it.columns } ?: 0
    }
}

/** A table as in the agreed drawing: hairlines between rows, a stronger line under the header, numbers to the right. */
@Composable
internal fun TableView(table: Block.Table, actions: BlockActions, modifier: Modifier = Modifier) {
    val grid = remember(table) { Grid(table) }
    val background = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val strong = MaterialTheme.colorScheme.onSurface
    val lines = remember { Lines() }
    val scroll = rememberScrollState()
    val path = LocalPath.current
    // No layout that composes while it measures: a table in a cell asks this one how wide it would like to be.
    Layout(
        content = {
            grid.places.forEachIndexed { i, place ->
                Box(
                    Modifier.semantics(mergeDescendants = true) { collectionItemInfo = CollectionItemInfo(place.row, place.rows, place.column, place.columns) }
                        .padding(CellPadding),
                ) {
                    // Each cell has places of its own, so folds in two cells don't open together.
                    CompositionLocalProvider(LocalPath provides path + i) { Cell(place.cell, actions) }
                }
            }
            // Behind the first column while it stays, one for each row: covers what slides under it, down the whole row.
            // A row whose first cell spans further has no cover; that cell slides with the rest.
            repeat(grid.rows) { Box(Modifier.testTag("pinned").background(background)) }
        },
        modifier = modifier.fillMaxWidth().background(background, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp)
            // How wide the page is, before the table may slide.
            .layout { measurable, constraints ->
                lines.viewport = constraints.maxWidth
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
            .testTag("table").horizontalScroll(scroll)
            .semantics { collectionInfo = CollectionInfo(grid.rows, grid.columns) }
            // Over the cells, so the first column's cover doesn't hide them.
            .drawWithContent {
                drawContent()
                val thin = 1.dp.toPx()
                val thick = 1.5.dp.toPx()
                val width = max(size.width, lines.width.toFloat())
                drawLine(strong, Offset(0f, thick / 2), Offset(width, thick / 2), thick)
                lines.rowBottoms.fastForEachIndexed { r, y ->
                    val last = r == lines.rowBottoms.lastIndex
                    val header = r < lines.headerRows
                    drawLine(if (last || header && r == lines.headerRows - 1) strong else line, Offset(0f, y.toFloat()), Offset(width, y.toFloat()), if (last || header) thick else thin)
                }
                // Where the first column stays and the rest slides under it.
                if (scroll.value > 0 && lines.pinnedWidth > 0) {
                    val x = scroll.value + lines.pinnedWidth.toFloat()
                    drawLine(line, Offset(x, 0f), Offset(x, size.height), thin)
                }
            },
    ) { all, _ ->
        val measurables = all.take(grid.places.size)
        val covers = all.drop(grid.places.size)
        // Asked how wide it would like to be, the table has no page yet.
        val viewport = lines.viewport.takeIf { it != Constraints.Infinity } ?: 0
        val narrowest = NarrowestColumn.roundToPx()
        val widest = WidestColumn.roundToPx()
        val wants = grid.places.mapIndexed { i, place ->
            val least = if (place.cell.blocks.any { it is Block.Image }) PictureColumn.roundToPx() else narrowest
            measurables[i].maxIntrinsicWidth(Constraints.Infinity).coerceIn(least, max(least, widest * place.columns))
        }
        val widths = IntArray(grid.columns)
        grid.places.forEachIndexed { i, place -> if (place.columns == 1) widths[place.column] = max(widths[place.column], wants[i]) }
        grid.places.forEachIndexed { i, place ->
            val spanned = (place.column until place.column + place.columns)
            val has = spanned.sumOf { widths[it] }
            // A long cell across short columns wraps inside the page, not across several screens.
            val short = minOf(wants[i], max(has, viewport)) - has
            if (short > 0) spanned.forEach { widths[it] += short / place.columns + if (it == spanned.last) short % place.columns else 0 }
        }
        // A table narrower than the page fills it, as in the drawing.
        val spare = viewport - widths.sum()
        if (spare > 0 && widths.sum() > 0) {
            val total = widths.sum()
            var given = 0
            widths.indices.forEach { c ->
                val more = if (c == widths.lastIndex) spare - given else spare * widths[c] / total
                widths[c] += more
                given += more
            }
        }
        val lefts = widths.runningFold(0) { x, w -> x + w }
        val placeables = grid.places.mapIndexed { i, place ->
            val width = lefts[place.column + place.columns] - lefts[place.column]
            measurables[i].measure(Constraints.fixedWidth(width.coerceAtMost(WIDEST_CELL)))
        }
        val heights = IntArray(grid.rows)
        grid.places.forEachIndexed { i, place -> if (place.rows == 1) heights[place.row] = max(heights[place.row], placeables[i].height) }
        grid.places.forEachIndexed { i, place ->
            val spanned = (place.row until place.row + place.rows)
            val short = placeables[i].height - spanned.sumOf { heights[it] }
            if (short > 0) heights[spanned.last] += short
        }
        val tops = heights.toList().runningFold(0) { y, h -> y + h }
        val width = lefts.last()
        val rowsOf = grid.places.groupBy { it.row }
        lines.rowBottoms = tops.drop(1)
        lines.headerRows = (0 until grid.rows).takeWhile { r -> rowsOf[r].orEmpty().all { it.cell.header } }.count()
        lines.width = width
        // The first column stays only while it leaves room to read the others beside it.
        val first = widths.firstOrNull() ?: 0
        lines.pinnedWidth = if (width > viewport && first <= viewport * 2 / 5) first else 0
        val pinnedRows = BooleanArray(grid.rows)
        if (lines.pinnedWidth > 0) {
            grid.places.filter { it.column == 0 && it.columns == 1 }.forEach { place -> (place.row until place.row + place.rows).forEach { pinnedRows[it] = true } }
        }
        val coverings = covers.mapIndexed { r, cover ->
            cover.measure(if (pinnedRows[r]) Constraints.fixed(lines.pinnedWidth, tops[r + 1] - tops[r]) else Constraints.fixed(0, 0))
        }
        layout(width, tops.last()) {
            placeables.forEachIndexed { i, placeable ->
                val place = grid.places[i]
                val pinned = lines.pinnedWidth > 0 && place.column == 0 && place.columns == 1
                if (pinned) {
                    placeable.place(scroll.value, tops[place.row], zIndex = 1f)
                } else {
                    placeable.place(lefts[place.column], tops[place.row])
                }
            }
            coverings.forEachIndexed { r, cover -> cover.place(scroll.value, tops[r], zIndex = 0.5f) }
        }
    }
}

/** What the drawing of the lines needs from the last measuring. */
private class Lines {
    var viewport = 0
    var rowBottoms: List<Int> = emptyList()
    var headerRows = 0
    var width = 0
    var pinnedWidth = 0
}

@Composable
private fun Cell(cell: TableCell, actions: BlockActions) {
    val style = if (cell.header) HeaderText else CellText
    // Only plain words: a link, a footnote or a style in the cell is kept as it is.
    val only = (cell.blocks.singleOrNull() as? Block.Paragraph)?.takeIf { paragraph -> paragraph.spans.all { it is Span.Text } }
    val number = only?.spans?.plainText()?.trim()?.takeIf { it.length <= 24 && Number.matches(it) }
    if (number != null && !cell.header) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
            Text(number, style = style.copy(fontFamily = FactFont, textAlign = TextAlign.End))
        }
    } else {
        CompositionLocalProvider(LocalBodyText provides style, LocalQuoted provides true) { BlockColumnTight(cell.blocks, actions) }
    }
}
