package app.redacted.reader.reader

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * The hairlines between rows, over the cells (one table look, under the heading too). A line stops where a cell spans
 * across it; a body row's line that has slid under the heading row while it [stays] is hidden there, as the row is.
 * [slid] is how far the table has slid sideways, where the row names stay.
 */
internal fun DrawScope.rowLines(grid: Grid, lines: Lines, color: Color, stays: Int, slid: Int, width: Float) {
    val thin = 1.dp.toPx()
    val headingBottom = (lines.rowBottoms.getOrNull(lines.headerRows - 1) ?: 0) + stays
    lines.rowBottoms.forEachIndexed { r, bottom ->
        if (r == lines.rowBottoms.lastIndex) return@forEachIndexed
        val inHeading = r < lines.headerRows
        val y = (bottom + if (inHeading) stays else 0).toFloat()
        if (!inHeading && y <= headingBottom) return@forEachIndexed
        var x = 0f
        for ((from, to) in spanningGaps(grid, lines, r, slid)) {
            if (from > x) drawLine(color, Offset(x, y), Offset(from, y), thin)
            x = max(x, to)
        }
        if (x < width) drawLine(color, Offset(x, y), Offset(width, y), thin)
    }
}

/**
 * Where cells span across the line under row [r], from left to right: a row name that stays is where it stays, and
 * another cell is hidden where it has slid under the row names, so it makes no gap there.
 */
private fun spanningGaps(grid: Grid, lines: Lines, r: Int, slid: Int): List<Pair<Float, Float>> {
    val pinned = slid.toFloat() to (slid + lines.pinnedWidth).toFloat()
    return grid.places.filter { it.row <= r && it.row + it.rows - 1 > r }.flatMap { place ->
        val from = lines.lefts[place.column].toFloat()
        val to = lines.lefts[place.column + place.columns].toFloat()
        when {
            lines.pinnedWidth <= 0 -> listOf(from to to)
            place.column == 0 && place.columns == 1 -> listOf(pinned)
            else -> listOf(from to minOf(to, pinned.first), maxOf(from, pinned.second) to to).filter { it.first < it.second }
        }
    }.sortedBy { it.first }
}
