package app.redacted.reader.model

/**
 * The page as its reader knows it so far: a part behind a passcode is empty until it [isOpen], by the way to it. Every block
 * keeps its place, so a way into the page leads to the same block in both.
 */
fun List<Block>.beforeLocks(isOpen: (List<Int>) -> Boolean): List<Block> = beforeLocks(emptyList(), isOpen)

private fun List<Block>.beforeLocks(above: List<Int>, isOpen: (List<Int>) -> Boolean): List<Block> =
    mapIndexed { index, block -> block.beforeLocks(above + index, isOpen) }

/** The way to a block goes by its place in what holds it: the item of a list, the cell of a table counted through its rows, the tab. */
private fun Block.beforeLocks(path: List<Int>, isOpen: (List<Int>) -> Boolean): Block {
    fun List<Block>.known(vararg at: Int) = beforeLocks(path + at.toList(), isOpen)
    return when (this) {
        is Block.Collapsible -> copy(blocks = if (passcode != null && !isOpen(path)) emptyList() else blocks.known())

        is Block.Tabs -> copy(tabs = tabs.mapIndexed { at, tab -> tab.copy(blocks = tab.blocks.known(at)) })

        is Block.Quote -> copy(blocks = blocks.known())

        is Block.Notice -> copy(blocks = blocks.known())

        is Block.Framed -> copy(blocks = blocks.known())

        is Block.Clipping -> copy(body = body.known())

        is Block.ListBlock -> copy(items = items.mapIndexed { at, item -> item.known(at) })

        is Block.Table -> {
            var at = 0
            copy(rows = rows.map { row -> row.map { cell -> cell.copy(blocks = cell.blocks.known(at++)) } })
        }

        else -> this
    }
}

/** The footnotes whose numbers stand only in parts behind a passcode that isn't given yet. */
fun List<Block>.lockedNotes(isOpen: (List<Int>) -> Boolean): Set<Int> = numbers(this) - numbers(beforeLocks(isOpen))

/** Every footnote's number that stands somewhere in [blocks]. */
private fun numbers(blocks: List<Block>): Set<Int> = blocks.flatMapTo(mutableSetOf()) { block ->
    block.ownWords().everySpan().filterIsInstance<Span.FootnoteRef>().map { it.number } + numbers(block.inside)
}
