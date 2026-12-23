package app.redacted.reader.parser.css

import app.redacted.reader.parser.isBare
import org.jsoup.nodes.Element

/**
 * Reads from the lines a part of a grid is put on whether it still follows what is written before it. Asked about each
 * part once, in the order they are written: it remembers how far each box has got.
 */
internal class GridOrder(private val cascade: Cascade) {
    private val reached = HashMap<Element, Reached>()

    /** Whether the [element] is put before a part written earlier, or on lines that can't be told. */
    fun turns(element: Element): Boolean {
        val own = spot(element)
        val box = reached.getOrPut(element.parent() ?: return false) { Reached() }
        return when {
            own.row == UNKNOWN || element.hasAttr(GONE) -> own.row != null
            own.row == null -> !box.leavesRoomFor(element)
            box.holdsUnplaced() || !own.follows(box.last) -> true
            else -> false.also { box.last = own }
        }
    }

    private fun spot(element: Element): Spot {
        val row = line(element, "grid-row-start")
        // An end without a start is counted back from there.
        return Spot(row ?: line(element, "grid-row-end")?.let { UNKNOWN }, line(element, "grid-column-start"))
    }

    /** The line the element starts at, null when the grid chooses it. */
    private fun line(element: Element, side: String): Int? {
        val value = cascade.value(element, side)?.trim()?.lowercase() ?: return null
        val chosen = value == "auto" || value in WIDE_KEYWORDS || value.startsWith("span")
        return if (chosen) null else value.toIntOrNull()?.takeIf { it > 0 } ?: UNKNOWN
    }

    /** The lines a part starts at; null where the grid chooses. */
    private data class Spot(val row: Int?, val column: Int?) {
        fun follows(earlier: Spot?): Boolean = when {
            earlier?.row == null || row == null -> true
            row != earlier.row -> row > earlier.row
            column == null -> earlier.column == null || earlier.column == 1
            else -> earlier.column != null && earlier.column != UNKNOWN && column > earlier.column
        }
    }

    /** How far the parts of one box have got. */
    private class Reached {
        /** The last part put on a row. */
        var last: Spot? = null

        /** Parts the grid places by itself, which a later part put on a row may end up before. */
        private val unplaced = ArrayDeque<Element>()

        fun holdsUnplaced(): Boolean {
            // Empty ones are let go of, so that no part is looked through twice.
            while (unplaced.lastOrNull()?.isBare() == true) unplaced.removeLast()
            return unplaced.isNotEmpty()
        }

        /** What the grid places by itself follows a first row, but may fill a gap above a later one. */
        fun leavesRoomFor(element: Element): Boolean {
            val follows = last?.row.let { it == null || it == 1 }
            if (follows) unplaced.addLast(element)
            return follows || element.isBare()
        }
    }

    private companion object {
        /** A named line, or one counted from the end. */
        const val UNKNOWN = 0
    }
}
