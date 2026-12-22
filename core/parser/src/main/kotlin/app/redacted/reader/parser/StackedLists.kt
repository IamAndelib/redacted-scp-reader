package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.model.Tab
import app.redacted.reader.model.TableCell
import app.redacted.reader.model.plainText

/** A titled list of links to pages, and the blocks it was written as. */
private class LinkList(val name: String, val rows: List<List<TableCell>>, val from: List<Block>)

/**
 * Titled lists of links under each other (most "More by" folds) as tabs, like lists side by side. Lists of one title share
 * a tab. Every other table, and a list on its own, stays as it is.
 */
internal fun List<Block>.stackedLists(): List<Block> {
    if (count { it is Block.Table } < 2) return this
    val result = mutableListOf<Block>()
    val run = mutableListOf<LinkList>()
    fun close() {
        val byName = run.groupBy { it.name }
        if (byName.size > 1) {
            result += Block.Tabs(byName.map { (name, lists) -> Tab(name, listOf(Block.Table(lists.flatMap { it.rows }))) }, columns = true)
        } else {
            run.forEach { result += it.from }
        }
        run.clear()
    }
    var at = 0
    while (at < size) {
        // The wiki also writes the title of a list that has nothing in it: that adds nothing to one of the same name.
        val list = linkListAt(at)?.takeIf { it.rows.isNotEmpty() || run.any { other -> other.name == it.name } }
        if (list == null) {
            close()
            result += this[at]
            at++
        } else {
            run += list
            at += list.from.size
        }
    }
    close()
    return result
}

/** The list that starts at [at]: a table under its own title, or a bold line or heading and the table under it. */
private fun List<Block>.linkListAt(at: Int): LinkList? {
    val block = this[at]
    if (block is Block.Table) {
        val name = block.title() ?: return null
        val rows = block.rows.drop(1)
        return LinkList(name, rows, listOf(block)).takeIf { rows.isEmpty() || rows.areLinks() }
    }
    val table = getOrNull(at + 1) as? Block.Table ?: return null
    if (table.title() != null || !table.rows.areLinks()) return null
    val spans = (block as? Block.Paragraph)?.spans ?: (block as? Block.Heading)?.spans
    return block.lineName()?.takeIf { spans?.areOnlyWords() == true }?.let { LinkList(it, table.rows, listOf(block, table)) }
}

/** The words of a first row that is one heading across the table. */
private fun Block.Table.title(): String? {
    val cell = rows.first().singleOrNull()?.takeIf { it.header } ?: return null
    val spans = (cell.blocks.singleOrNull() as? Block.Paragraph)?.spans?.takeIf { it.areOnlyWords() }
    return spans?.plainText()?.trim()?.takeIf { it.isNotEmpty() }
}

/** Whether every row leads to a page, under the names of the columns if there are any. */
private fun List<List<TableCell>>.areLinks(): Boolean {
    val rows = dropWhile { row -> row.all { it.header } }
    return rows.isNotEmpty() && rows.all { row -> row.any { it.isLink() } }
}

private fun TableCell.isLink(): Boolean {
    val spans = (blocks.singleOrNull() as? Block.Paragraph)?.spans.orEmpty()
    return spans.any { it is Span.Link } && spans.all { it is Span.Link || (it is Span.Text && it.text.isBlank()) }
}

/** A tab's name can't be tapped, so a line that leads somewhere stays a line. */
private fun List<Span>.areOnlyWords(): Boolean = all { span ->
    when (span) {
        is Span.Text -> true
        is Span.Bold -> span.spans.areOnlyWords()
        is Span.Italic -> span.spans.areOnlyWords()
        is Span.Underline -> span.spans.areOnlyWords()
        else -> false
    }
}
