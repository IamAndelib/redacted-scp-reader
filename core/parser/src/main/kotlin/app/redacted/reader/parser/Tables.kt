package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.model.Tab
import app.redacted.reader.model.TableCell
import app.redacted.reader.model.plainText
import org.jsoup.nodes.Element

/** Rows in the order the page shows them, from the table's head, body and foot alike. A table without cells shows nothing. */
internal fun WikidotParser.table(table: Element): List<Block> {
    val rows = table.select("tr").filter { it.closest("table") == table && !it.isHidden() }.map { row ->
        row.children().filter { (it.normalName() == "td" || it.normalName() == "th") && !it.isHidden() }.map { cell ->
            TableCell(blocks(cell), cell.normalName() == "th", cell.span("colspan"), cell.span("rowspan"))
        }
    }.filter { it.isNotEmpty() }
    return when {
        rows.isEmpty() -> emptyList()
        else -> columnsOfLists(rows)?.let(::listOf) ?: layoutOnly(rows) ?: listOf(Block.Table(rows))
    }
}

/**
 * A table whose cells hold tables only lays them out (a rating box around a credit table): its cells' contents
 * follow one another, so each inner table is measured, shown and counted on its own. So does the one the wiki puts
 * around its table of contents. Null for any other table.
 */
internal fun WikidotParser.layoutOnly(rows: List<List<TableCell>>): List<Block>? = rows.flatten().takeIf { cells ->
    cells.any { cell -> cell.blocks.any { it is Block.Table || it == Block.Contents } }
}?.flatMap { it.blocks }

/**
 * A table that only sets lists side by side (More by, hubs): one row of 2 to 4 cells, maybe under a heading row,
 * each cell a list, or a bold or heading line and a list or a table. Shown as tabs, named by that line or the heading's cell
 * (else 1, 2, …). The line becomes the tab's name, so every word stays. Null for any other table.
 */
internal fun WikidotParser.columnsOfLists(rows: List<List<TableCell>>): Block.Tabs? {
    val heading = rows.first().takeIf { rows.size == 2 && it.all(TableCell::header) }
    val cells = rows.last().takeIf { rows.size == 1 || heading != null } ?: return null
    if (cells.size !in 2..4 || (heading != null && heading.size != cells.size)) return null
    if (cells.any { it.header || it.columnSpan > 1 || it.rowSpan > 1 }) return null
    val tabs = cells.mapIndexed { i, cell ->
        val line = cell.blocks.firstOrNull()?.lineName()
        val lists = if (line != null) cell.blocks.drop(1) else cell.blocks
        val above =
            (heading?.get(i)?.blocks?.singleOrNull() as? Block.Paragraph)?.spans?.plainText()?.trim()?.takeIf { it.isNotEmpty() }
        if (heading != null && above == null) return null
        val named = above ?: line
        // A named table is a list too (a page's links with their scores); an unnamed one may be data side by side.
        if (lists.isEmpty() || lists.any { it !is Block.ListBlock && !(it is Block.Table && named != null) }) return null
        Tab(named ?: "${i + 1}", if (heading != null && line != null) cell.blocks else lists)
    }
    return Block.Tabs(tabs, columns = true)
}

/** The words of a heading, or of a paragraph that is all bold: a list's name. */
internal fun Block.lineName(): String? = when (this) {
    is Block.Heading -> spans.plainText().trim()

    // All bold: a plain line above a list says what it holds and stays with it.
    is Block.Paragraph ->
        spans.takeIf {
            it.any { span -> span is Span.Bold } &&
                it.all { span -> span is Span.Bold || (span is Span.Text && span.text.isBlank()) }
        }
            ?.plainText()?.trim()

    else -> null
}?.takeIf { it.isNotEmpty() }

/** How many columns or rows a cell takes. Browsers read what isn't a number as one, and stop at 1000. */
private fun Element.span(name: String) = attr(name).trim().toIntOrNull()?.takeIf { it > 0 }?.coerceAtMost(1000) ?: 1
