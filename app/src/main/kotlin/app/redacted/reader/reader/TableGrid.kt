package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.model.TableCell
import app.redacted.reader.model.plainText
import kotlin.math.max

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

/** Spreads what cells want over the columns they stand in: one column first, then what the wider ones still need. */
internal fun spread(grid: Grid, wants: List<Int>): IntArray {
    val widths = IntArray(grid.columns)
    grid.places.forEachIndexed { i, place -> if (place.columns == 1) widths[place.column] = max(widths[place.column], wants[i]) }
    grid.places.forEachIndexed { i, place ->
        val spanned = (place.column until place.column + place.columns)
        val short = wants[i] - spanned.sumOf { widths[it] }
        if (short > 0) spanned.forEach { widths[it] += short / place.columns + if (it == spanned.last) short % place.columns else 0 }
    }
    return widths
}
