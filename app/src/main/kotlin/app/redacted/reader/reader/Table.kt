package app.redacted.reader.reader

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.splineBasedDecay
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEachIndexed
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.rowShade
import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.model.TableCell
import app.redacted.reader.model.plainText
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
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

/** About how high a row of short cells is, before the rows are measured. */
private val GUESSED_ROW = 40.dp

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

    /** How many rows at the top are all heading cells. */
    val headingRows: Int = run {
        val byRow = places.groupBy { it.row }
        (0 until rows).takeWhile { r -> byRow[r].orEmpty().let { it.isNotEmpty() && it.all { place -> place.cell.header } } }.count()
    }

    /**
     * Whether the first column names the rows below the heading: each of those cells a short label (24 letters at most)
     * in plain words, none empty, no two the same. Only then does it stay at the left of the full table.
     */
    val namesRows: Boolean = run {
        // A cell across the whole row is a line of its own, not a row's name.
        val names = places.filter { it.column == 0 && it.columns == 1 && it.row >= headingRows }
        names.isNotEmpty() && names.map { place ->
            (place.cell.blocks.singleOrNull() as? Block.Paragraph)?.spans?.takeIf { spans ->
                spans.all { it is Span.Text }
            }?.plainText()?.trim()
        }.let { labels -> labels.all { it != null && it.isNotEmpty() && it.length <= 24 } && labels.toSet().size == labels.size }
    }
}

/** Whether a table is shown whole: its longest words fit in [room], and it isn't many columns of long cells. */
internal fun fits(least: Int, most: Int, columns: Int, room: Int): Boolean = least <= room && (columns <= MOST_COLUMNS || most <= room * 2)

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

/** More than this many columns are shown whole only when their cells are short. */
private const val MOST_COLUMNS = 5

/** A longer table is a card: a window this many rows high that the table moves in. */
private const val WINDOW_ROWS = 5

/** Where a table is never a card: inside a table's cell, or as a list side by side ([ColumnTab]). */
internal val LocalInTable = compositionLocalOf { false }

/**
 * A table on the page: whole when it fits like a browser would show it and is at most [WINDOW_ROWS] rows long,
 * otherwise a card the table moves in, which expands to the whole table.
 */
@Composable
internal fun TableBlock(table: Block.Table, actions: BlockActions, modifier: Modifier = Modifier) {
    if (LocalInTable.current) return TableView(table, actions, modifier)
    val grid = remember(table) { Grid(table) }
    // Here, not in the card: in landscape for the full table, the page may then have room for the whole table.
    var open by rememberSaveable { mutableStateOf(false) }
    // The width at which the table was found too wide; at another width it is measured again.
    var cardAt by rememberSaveable(table) { mutableIntStateOf(-1) }
    // How high the card was: while the table is measured again it keeps that room, so the page doesn't move under
    // the reader, who would otherwise find the next block on top.
    var cardHigh by rememberSaveable(table) { mutableIntStateOf(0) }
    if (cardAt >= 0 || grid.rows > WINDOW_ROWS) {
        Box(
            modifier.layout { measurable, constraints ->
                if (cardAt >= 0 && constraints.maxWidth != cardAt) cardAt = -1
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
            if (room != Constraints.Infinity &&
                !fits(whole.minIntrinsicWidth(Constraints.Infinity), whole.maxIntrinsicWidth(Constraints.Infinity), grid.columns, room)
            ) {
                cardAt = room
                layout(room, cardHigh) {}
            } else {
                val placeable = whole.measure(constraints)
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
        }
    }
    // Turned sideways, the page is shorter and may scroll this card out of the list: it stays while the table is open.
    val pins = LocalPinnableContainer.current
    DisposableEffect(open, pins) {
        val pin = if (open) pins?.pin() else null
        onDispose { pin?.release() }
    }
    if (open) TableScreen(table, grid, actions) { open = false }
}

/**
 * A table too wide or too long for the page, as a card: what it holds, then a window [WINDOW_ROWS] rows high that the
 * table moves in both ways, its heading and row names staying; the edges fade where there is more. At the window's end
 * the page carries on. Expand table shows it whole.
 */
@Composable
private fun TableCard(table: Block.Table, grid: Grid, actions: BlockActions, onExpand: () -> Unit) {
    val ground = MaterialTheme.colorScheme.surfaceContainerLow
    val across = rememberScrollState()
    val down = rememberScrollState()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(ground).padding(top = 12.dp)) {
        Row(Modifier.padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Glyph(Glyphs.TABLE, null, size = 16.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tableSize(grid), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        Box(Modifier.padding(top = 4.dp)) {
            TableView(table, actions, Modifier, scroll = across, fit = false, down = down, window = WINDOW_ROWS)
            val fade = 56.dp
            if (across.canScrollForward) {
                Box(
                    Modifier.testTag(
                        "fade-end",
                    ).matchParentSize().wrapContentWidth(
                        Alignment.End,
                    ).width(fade).background(Brush.horizontalGradient(listOf(Color.Transparent, ground))),
                )
            }
            if (down.canScrollForward) {
                Box(
                    Modifier.testTag(
                        "fade-bottom",
                    ).matchParentSize().wrapContentHeight(
                        Alignment.Bottom,
                    ).height(fade / 2).background(Brush.verticalGradient(listOf(Color.Transparent, ground))),
                )
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
        TextAction(
            stringResource(R.string.expand_table, pluralStringResource(R.plurals.table_rows, grid.rows, grid.rows)),
            onExpand,
            Modifier.padding(horizontal = 6.dp),
            glyph = Glyphs.EXPAND,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun tableSize(grid: Grid) = stringResource(
    R.string.table_size,
    pluralStringResource(R.plurals.table_columns, grid.columns, grid.columns),
    pluralStringResource(R.plurals.table_rows, grid.rows, grid.rows),
)

/** The whole table over the screen, in landscape on a phone; its first column and header row stay while it slides. */
@Composable
private fun TableScreen(table: Block.Table, grid: Grid, actions: BlockActions, onClose: () -> Unit) {
    var sideways by rememberSaveable { mutableStateOf(true) }
    Landscape(sideways)
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(end = 4.dp),
                    Arrangement.spacedBy(4.dp),
                    Alignment.CenterVertically,
                ) {
                    IconButton(onClose) { Glyph(Glyphs.CLOSE, stringResource(R.string.close)) }
                    Text(tableSize(grid), Modifier.weight(1f).testTag("table-title"), fontWeight = FontWeight.SemiBold)
                    TurnMark(sideways, { sideways = !sideways })
                }
                CompositionLocalProvider(LocalInTable provides true) {
                    TableView(table, actions, Modifier.padding(horizontal = 12.dp).weight(1f, fill = false), pan = true)
                }
            }
        }
    }
}

/**
 * A table as in the agreed drawing: hairlines between rows, numbers to the right. With [fit], it wraps its columns as a
 * browser would when their longest words fit; otherwise it slides sideways, and its first column stays when it names
 * the rows. With [down], it scrolls down too and its header row stays. With [pan] (the full table), one finger moves it
 * both ways at once and a flick carries on, and every other row is shaded. [slides] false keeps it still (the preview).
 */
@Composable
internal fun TableView(
    table: Block.Table,
    actions: BlockActions,
    modifier: Modifier = Modifier,
    scroll: ScrollState = rememberScrollState(),
    lines: Lines = remember { Lines() },
    fit: Boolean = true,
    pan: Boolean = false,
    down: ScrollState? = if (pan) rememberScrollState() else null,
    slides: Boolean = true,
    window: Int = 0,
) {
    val grid = remember(table) { Grid(table) }
    val background = MaterialTheme.colorScheme.surfaceContainerLow
    val shaded = rowShade(background)
    val line = MaterialTheme.colorScheme.outlineVariant
    val shadow = MaterialTheme.colorScheme.scrim
    val path = LocalPath.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Every other row below the heading, in the full table.
    val shade = { r: Int -> pan && r >= grid.headingRows && (r - grid.headingRows) % 2 == 1 }
    val policy = remember(grid, lines, fit) { TablePolicy(grid, lines, fit, scroll, down) }
    // With a window, as high as its first rows once they are measured; until then about as high.
    val density = LocalDensity.current
    var windowHigh by remember(table, window) { mutableIntStateOf(with(density) { (GUESSED_ROW * window).roundToPx() }) }
    // No layout that composes while it measures: a table in a cell asks this one how wide it would like to be.
    Layout(
        content = {
            grid.places.forEachIndexed { i, place ->
                Box(
                    Modifier.semantics(mergeDescendants = true) {
                        collectionItemInfo =
                            CollectionItemInfo(place.row, place.rows, place.column, place.columns)
                    }
                        .padding(CellPadding),
                ) {
                    // Each cell has places of its own, so folds in two cells don't open together.
                    CompositionLocalProvider(LocalPath provides path + i, LocalInTable provides true) { Cell(place.cell, actions) }
                }
            }
            // Behind the first column while it stays, one for each row: covers what slides under it, down the whole row.
            // A row whose first cell spans further has no cover; that cell slides with the rest.
            repeat(grid.rows) { r -> Box(Modifier.testTag("pinned").background(if (shade(r)) shaded else background)) }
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
            .testTag("table")
            // Panning, one gesture moves both ways: the two scrolls take no gestures of their own.
            .then(if (pan && down != null) Modifier.pan(scroll, down, rtl) else Modifier)
            .then(if (window > 0) Modifier.heightIn(max = with(density) { windowHigh.toDp() }) else Modifier)
            .horizontalScroll(scroll, enabled = slides && !pan)
            .then(if (down != null) Modifier.verticalScroll(down, enabled = !pan) else Modifier)
            .then(
                if (window > 0) {
                    Modifier.layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        lines.rowBottoms.getOrNull(window - 1)?.let { windowHigh = it }
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    }
                } else {
                    Modifier
                },
            )
            .semantics { collectionInfo = CollectionInfo(grid.rows, grid.columns) }
            // Over the cells, so the first column's cover doesn't hide them.
            .drawWithContent {
                val width = max(size.width, lines.width.toFloat())
                val tops = listOf(0) + lines.rowBottoms
                // Every other row shaded, behind the cells.
                lines.rowBottoms.fastForEachIndexed { r, bottom ->
                    if (shade(r)) drawRect(shaded, Offset(0f, tops[r].toFloat()), Size(width, (bottom - tops[r]).toFloat()))
                }
                drawContent()
                rowLines(grid, lines, line, stays = down?.value ?: 0, slid = scroll.value, width = width)
                // A soft shadow where the rest slides under the row names.
                if (scroll.value > 0 && lines.pinnedWidth > 0) {
                    val x = scroll.value + lines.pinnedWidth.toFloat()
                    val soft = 8.dp.toPx()
                    drawRect(
                        Brush.horizontalGradient(listOf(shadow.copy(alpha = 0.25f), Color.Transparent), x, x + soft),
                        Offset(x, 0f),
                        Size(soft, size.height),
                    )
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
        val widths = if (fit && viewport > 0 &&
            least.sum() <= viewport
        ) {
            fitColumns(least, most, viewport)
        } else {
            slidingColumns(cells, viewport)
        }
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
        lines.pinnedWidth = if (width > viewport && grid.namesRows && first <= viewport * 2 / 5) first else 0
        val pinnedRows = BooleanArray(grid.rows)
        if (lines.pinnedWidth > 0) {
            grid.places.filter { it.column == 0 && it.columns == 1 }.forEach { place ->
                (place.row until place.row + place.rows).forEach {
                    pinnedRows[it] =
                        true
                }
            }
        }
        val coverings = covers.mapIndexed { r, cover ->
            cover.measure(if (pinnedRows[r]) Constraints.fixed(lines.pinnedWidth, tops[r + 1] - tops[r]) else Constraints.fixed(0, 0))
        }
        val header = tops.getOrElse(lines.headerRows) { 0 }
        val headerCovering = headerCover.measure(
            if (down != null &&
                lines.headerRows > 0
            ) {
                Constraints.fixed(width, header)
            } else {
                Constraints.fixed(0, 0)
            },
        )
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
            coverings.forEachIndexed { r, cover ->
                cover.place(
                    scroll.value,
                    tops[r] + if (r <
                        lines.headerRows
                    ) {
                        stays
                    } else {
                        0
                    },
                    zIndex = if (r < lines.headerRows && down != null) 2.5f else 0.5f,
                )
            }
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

/**
 * One finger moves the table both ways at once, and a flick carries on and slows down, as a map does: [across] and
 * [down] follow it together. A new touch stops a flick.
 */
private fun Modifier.pan(across: ScrollState, down: ScrollState, rtl: Boolean): Modifier = pointerInput(across, down, rtl) {
    val decay = splineBasedDecay<Float>(this)
    val tracker = VelocityTracker()
    val sideways = if (rtl) 1f else -1f
    coroutineScope {
        var flicks = emptyList<Job>()
        detectDragGestures(
            onDragStart = {
                flicks.forEach { it.cancel() }
                tracker.resetTracking()
            },
            onDrag = { change, drag ->
                tracker.addPointerInputChange(change)
                change.consume()
                across.dispatchRawDelta(sideways * drag.x)
                down.dispatchRawDelta(-drag.y)
            },
            onDragEnd = {
                val velocity = tracker.calculateVelocity()
                flicks = listOf(launch { across.flick(sideways * velocity.x, decay) }, launch { down.flick(-velocity.y, decay) })
            },
        )
    }
}

/** Carries on at [velocity] pixels a second, slowing down, until it stops or meets an end. */
private suspend fun ScrollState.flick(velocity: Float, decay: DecayAnimationSpec<Float>) = scroll {
    var last = 0f
    AnimationState(0f, velocity).animateDecay(decay) {
        val delta = value - last
        last = value
        if (abs(scrollBy(delta) - delta) > 0.5f) cancelAnimation()
    }
}
