package app.redacted.reader.reader

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.redacted.reader.R
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import kotlinx.coroutines.launch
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
/** A picture in a table that wraps is never narrower than this. */
private val SmallestPicture = 96.dp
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

/** Whether a table is shown whole: its longest words fit in [room], and it isn't many columns of long cells. */
internal fun fits(least: Int, most: Int, columns: Int, room: Int): Boolean =
    least <= room && (columns <= MOST_COLUMNS || most <= room * 2)

/**
 * Column widths as a browser gives them: whole when they fit, with the rest of the page in proportion; otherwise each
 * keeps its longest word and gets a share of the room in proportion to how much more it wants.
 */
internal fun fitColumns(least: IntArray, most: IntArray, room: Int): IntArray {
    val wanted = most.indices.map { max(most[it], least[it]) }
    if (wanted.sum() <= room) {
        val total = wanted.sum().coerceAtLeast(1)
        val spare = room - wanted.sum()
        var given = 0
        return IntArray(most.size) { c ->
            val more = if (c == most.lastIndex) spare - given else spare * wanted[c] / total
            given += more
            wanted[c] + more
        }
    }
    val share = (room - least.sum()).coerceAtLeast(0)
    val beyond = wanted.indices.sumOf { wanted[it] - least[it] }.coerceAtLeast(1)
    var given = 0
    return IntArray(least.size) { c ->
        val more = if (c == least.lastIndex) share - given else (share.toLong() * (wanted[c] - least[c]) / beyond).toInt()
        given += more
        least[c] + more
    }
}

/** Where an arrow slides a table to: the next column's edge beside the first column, which stays [pinned] wide. */
internal fun nextEdge(lefts: List<Int>, scroll: Int, pinned: Int, forward: Boolean, most: Int): Int {
    val edges = lefts.map { it - pinned }.filter { it >= 0 }
    val to = if (forward) edges.firstOrNull { it > scroll + 1 } ?: most else edges.lastOrNull { it < scroll - 1 } ?: 0
    return to.coerceIn(0, most)
}

/** More than this many columns are shown whole only when their cells are short. */
private const val MOST_COLUMNS = 5
private const val PREVIEW_ROWS = 4

/** Inside a table's cell, where a table is never a card. */
private val LocalInTable = compositionLocalOf { false }

/** A table on the page: whole when it fits like a browser would show it, otherwise a card that slides and expands. */
@Composable
internal fun TableBlock(table: Block.Table, actions: BlockActions, modifier: Modifier = Modifier) {
    if (LocalInTable.current) return TableView(table, actions, modifier)
    val grid = remember(table) { Grid(table) }
    // Here, not in the card: turned sideways for the full screen, the page may then have room for the whole table.
    var open by rememberSaveable { mutableStateOf(false) }
    // The width at which the table was found too wide; at another width it is measured again.
    var cardAt by rememberSaveable(table) { mutableIntStateOf(-1) }
    // How high the card was: while the table is measured again it keeps that room, so the page doesn't move under
    // the reader, who would otherwise find the next block on top.
    var cardHigh by rememberSaveable(table) { mutableIntStateOf(0) }
    if (cardAt >= 0) {
        Box(
            modifier.layout { measurable, constraints ->
                if (constraints.maxWidth != cardAt) cardAt = -1
                val placeable = measurable.measure(constraints)
                cardHigh = placeable.height
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            },
        ) { TableCard(table, grid, actions) { open = true } }
    } else {
        Layout({ TableView(table, actions) }, modifier) { measurables, constraints ->
            val whole = measurables.single()
            val room = constraints.maxWidth
            // The table is asked how narrow and how wide it can be before it is shown.
            if (room != Constraints.Infinity && !fits(whole.minIntrinsicWidth(Constraints.Infinity), whole.maxIntrinsicWidth(Constraints.Infinity), grid.columns, room)) {
                cardAt = room
                layout(room, cardHigh) {}
            } else {
                val placeable = whole.measure(constraints)
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
        }
    }
    if (open) TableScreen(table, grid, actions) { open = false }
}

/** A table too wide for the page: what it holds, the first rows sliding sideways, and a way to see it all. */
@Composable
private fun TableCard(table: Block.Table, grid: Grid, actions: BlockActions, onExpand: () -> Unit) {
    val scroll = rememberScrollState()
    val lines = remember { Lines() }
    val scope = rememberCoroutineScope()
    val ground = MaterialTheme.colorScheme.surfaceContainerLow
    val link = MaterialTheme.colorScheme.primary
    val preview = remember(table) { Block.Table(table.rows.take(PREVIEW_ROWS)) }
    fun slide(forward: Boolean) = scope.launch {
        scroll.animateScrollTo(nextEdge(lines.lefts, scroll.value, lines.pinnedWidth, forward, scroll.maxValue))
    }
    Column(Modifier.fillMaxWidth().background(ground, RoundedCornerShape(12.dp)).padding(top = 12.dp)) {
        Row(Modifier.padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Glyph(Glyphs.TABLE, null, size = 16.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tableSize(grid), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        Box(Modifier.padding(top = 4.dp)) {
            TableView(preview, actions, Modifier, scroll, lines, fit = false)
            val more = 44.dp
            // Read at the ends only: the scroll position itself changes every frame of a slide.
            if (scroll.canScrollBackward) {
                val pinned = with(LocalDensity.current) { lines.pinnedWidth.toDp() } + 8.dp
                Box(Modifier.testTag("fade-start").matchParentSize().padding(start = pinned).wrapContentWidth(Alignment.Start).width(more).background(Brush.horizontalGradient(listOf(ground, Color.Transparent))))
                Arrow(Glyphs.BACK, R.string.previous_column, link, Modifier.align(Alignment.CenterStart).padding(start = pinned)) { slide(false) }
            }
            if (scroll.canScrollForward) {
                Box(Modifier.testTag("fade-end").matchParentSize().wrapContentWidth(Alignment.End).width(more).background(Brush.horizontalGradient(listOf(Color.Transparent, ground))))
                Arrow(Glyphs.NEXT, R.string.next_column, link, Modifier.align(Alignment.CenterEnd)) { slide(true) }
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onExpand).padding(horizontal = 12.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.expand_table), color = link, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Glyph(Glyphs.EXPAND, null, size = 16.dp, color = link)
        }
    }
}

/** A plain arrow over the edge of the preview: the glyph alone, with room enough for a finger. */
@Composable
private fun Arrow(glyph: String, label: Int, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.size(36.dp, 48.dp).clickable(onClick = onClick), Alignment.Center) {
        Glyph(glyph, stringResource(label), size = 16.dp, color = color)
    }
}

@Composable
private fun tableSize(grid: Grid) = stringResource(
    R.string.table_size,
    pluralStringResource(R.plurals.table_columns, grid.columns, grid.columns),
    pluralStringResource(R.plurals.table_rows, grid.rows, grid.rows),
)

/** The whole table over the screen, turned sideways; its first column and header row stay while it slides. */
@Composable
private fun TableScreen(table: Block.Table, grid: Grid, actions: BlockActions, onClose: () -> Unit) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.safeDrawingPadding()) {
                Sideways {
                    Column {
                        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(end = 16.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                            IconButton(onClose) { Glyph(Glyphs.CLOSE, stringResource(R.string.close)) }
                            Text(tableSize(grid), Modifier.testTag("table-title"), fontWeight = FontWeight.SemiBold)
                        }
                        CompositionLocalProvider(LocalInTable provides true) {
                            TableView(table, actions, Modifier.padding(horizontal = 12.dp).weight(1f, fill = false), down = rememberScrollState())
                        }
                    }
                }
            }
        }
    }
}

/**
 * Where the room is taller than wide, [content] is drawn a quarter turn round, to be read with the phone held sideways.
 * The app itself is never turned: a phone whose rotation is locked would stay sideways after it, and every turn
 * builds the screen anew.
 */
@Composable
private fun Sideways(content: @Composable () -> Unit) = Layout(content) { measurables, constraints ->
    val wide = constraints.maxWidth
    val high = constraints.maxHeight
    val turn = high > wide
    val placeable = measurables.single().measure(if (turn) Constraints.fixed(high, wide) else Constraints.fixed(wide, high))
    layout(wide, high) {
        // Turned round its middle, with its top towards the phone's right edge, the way a phone turns to landscape.
        if (turn) placeable.placeWithLayer((wide - high) / 2, (high - wide) / 2) { rotationZ = 90f } else placeable.place(0, 0)
    }
}

/**
 * A table as in the agreed drawing: hairlines between rows, a stronger line under the header, numbers to the right.
 * With [fit], it wraps its columns as a browser would when their longest words fit; otherwise it slides sideways and
 * its first column stays. With [down], it scrolls down too and its header row stays.
 */
@Composable
internal fun TableView(
    table: Block.Table,
    actions: BlockActions,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
    lines: Lines = remember { Lines() },
    fit: Boolean = true,
    down: ScrollState? = null,
) {
    val grid = remember(table) { Grid(table) }
    val background = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val strong = MaterialTheme.colorScheme.onSurface
    val path = LocalPath.current
    val policy = remember(grid, lines, fit) { TablePolicy(grid, lines, fit, scroll, down) }
    // No layout that composes while it measures: a table in a cell asks this one how wide it would like to be.
    Layout(
        content = {
            grid.places.forEachIndexed { i, place ->
                Box(
                    Modifier.semantics(mergeDescendants = true) { collectionItemInfo = CollectionItemInfo(place.row, place.rows, place.column, place.columns) }
                        .padding(CellPadding),
                ) {
                    // Each cell has places of its own, so folds in two cells don't open together.
                    CompositionLocalProvider(LocalPath provides path + i, LocalInTable provides true) { Cell(place.cell, actions) }
                }
            }
            // Behind the first column while it stays, one for each row: covers what slides under it, down the whole row.
            // A row whose first cell spans further has no cover; that cell slides with the rest.
            repeat(grid.rows) { Box(Modifier.testTag("pinned").background(background)) }
            // Behind the header row while it stays.
            Box(Modifier.background(background))
        },
        modifier = modifier.fillMaxWidth().background(background, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp)
            // How wide the page is, before the table may slide.
            .layout { measurable, constraints ->
                lines.viewport = constraints.maxWidth
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
            .testTag("table").horizontalScroll(scroll)
            .then(if (down != null) Modifier.verticalScroll(down) else Modifier)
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
                // Under the header row where it stays.
                val stays = down?.value ?: 0
                if (stays > 0 && lines.headerRows > 0) {
                    val y = lines.rowBottoms[lines.headerRows - 1] + stays.toFloat()
                    drawLine(strong, Offset(0f, y), Offset(width, y), thick)
                }
                // Where the first column stays and the rest slides under it.
                if (scroll.value > 0 && lines.pinnedWidth > 0) {
                    val x = scroll.value + lines.pinnedWidth.toFloat()
                    drawLine(line, Offset(x, 0f), Offset(x, size.height), thin)
                }
            },
        measurePolicy = policy,
    )
}

/** What the drawing of the lines, and the arrows, need from the last measuring. */
internal class Lines {
    var viewport = 0
    var rowBottoms: List<Int> = emptyList()
    var headerRows = 0
    var width = 0
    var pinnedWidth = 0
    var lefts: List<Int> = emptyList()
}

/** Spreads what cells want over the columns they stand in: one column first, then what the wider ones still need. */
private fun spread(grid: Grid, wants: List<Int>): IntArray {
    val widths = IntArray(grid.columns)
    grid.places.forEachIndexed { i, place -> if (place.columns == 1) widths[place.column] = max(widths[place.column], wants[i]) }
    grid.places.forEachIndexed { i, place ->
        val spanned = (place.column until place.column + place.columns)
        val short = wants[i] - spanned.sumOf { widths[it] }
        if (short > 0) spanned.forEach { widths[it] += short / place.columns + if (it == spanned.last) short % place.columns else 0 }
    }
    return widths
}

private class TablePolicy(
    private val grid: Grid,
    private val lines: Lines,
    private val fit: Boolean,
    private val scroll: ScrollState,
    private val down: ScrollState?,
) : MeasurePolicy {
    private fun IntrinsicMeasureScope.least(cells: List<IntrinsicMeasurable>) = grid.places.mapIndexed { i, place ->
        if (place.cell.blocks.any { it is Block.Image }) SmallestPicture.roundToPx() else cells[i].minIntrinsicWidth(Constraints.Infinity)
    }

    private fun IntrinsicMeasureScope.most(cells: List<IntrinsicMeasurable>) = grid.places.mapIndexed { i, place ->
        val picture = if (place.cell.blocks.any { it is Block.Image }) PictureColumn.roundToPx() else 0
        max(picture, cells[i].maxIntrinsicWidth(Constraints.Infinity)).coerceAtMost(WIDEST_CELL)
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
        spread(grid, least(measurables.take(grid.places.size))).sum()

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
        spread(grid, most(measurables.take(grid.places.size))).sum().coerceAtMost(WIDEST_CELL)

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val cells = measurables.take(grid.places.size)
        val covers = measurables.subList(grid.places.size, grid.places.size + grid.rows)
        val headerCover = measurables.last()
        // Asked how wide it would like to be, the table has no page yet.
        val viewport = lines.viewport.takeIf { it != Constraints.Infinity } ?: 0
        val least = spread(grid, least(cells))
        val most = spread(grid, most(cells))
        val widths = if (fit && viewport > 0 && least.sum() <= viewport) fitColumns(least, most, viewport) else slidingColumns(cells, viewport)
        val lefts = widths.toList().runningFold(0) { x, w -> x + w }
        val placeables = grid.places.mapIndexed { i, place ->
            val width = lefts[place.column + place.columns] - lefts[place.column]
            cells[i].measure(Constraints.fixedWidth(width.coerceAtMost(WIDEST_CELL)))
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
        lines.lefts = lefts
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
        val header = tops.getOrElse(lines.headerRows) { 0 }
        val headerCovering = headerCover.measure(if (down != null && lines.headerRows > 0) Constraints.fixed(width, header) else Constraints.fixed(0, 0))
        return layout(width, tops.last()) {
            val stays = down?.value ?: 0
            placeables.forEachIndexed { i, placeable ->
                val place = grid.places[i]
                val pinned = lines.pinnedWidth > 0 && place.column == 0 && place.columns == 1
                val inHeader = place.row < lines.headerRows
                val x = if (pinned) scroll.value else lefts[place.column]
                val y = tops[place.row] + if (inHeader) stays else 0
                placeable.place(x, y, zIndex = (if (pinned) 1f else 0f) + (if (inHeader && down != null) 2f else 0f))
            }
            coverings.forEachIndexed { r, cover -> cover.place(scroll.value, tops[r] + if (r < lines.headerRows) stays else 0, zIndex = if (r < lines.headerRows && down != null) 2.5f else 0.5f) }
            headerCovering.place(0, stays, zIndex = 1.5f)
        }
    }

    /** Columns at their own width, up to a limit, for a table that slides. */
    private fun MeasureScope.slidingColumns(cells: List<Measurable>, viewport: Int): IntArray {
        val narrowest = NarrowestColumn.roundToPx()
        val widest = WidestColumn.roundToPx()
        val wants = grid.places.mapIndexed { i, place ->
            val least = if (place.cell.blocks.any { it is Block.Image }) PictureColumn.roundToPx() else narrowest
            cells[i].maxIntrinsicWidth(Constraints.Infinity).coerceIn(least, max(least, widest * place.columns))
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
        return widths
    }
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
