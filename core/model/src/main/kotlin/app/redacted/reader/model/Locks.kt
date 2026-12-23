package app.redacted.reader.model

/**
 * The page as its reader knows it so far: a part behind a passcode is empty until it [isOpen], by the way to it. Every block
 * keeps its place, so a way into the page leads to the same block in both.
 */
fun List<Block>.beforeLocks(isOpen: (List<Int>) -> Boolean): List<Block> = beforeLocks(emptyList(), isOpen)

private fun List<Block>.beforeLocks(above: List<Int>, isOpen: (List<Int>) -> Boolean): List<Block> = mapIndexed { index, block ->
    val path = above + index
    when (block) {
        is Block.Collapsible -> when {
            block.passcode != null && !isOpen(path) -> block.copy(blocks = emptyList())
            else -> block.copy(blocks = block.blocks.beforeLocks(path, isOpen))
        }

        is Block.Tabs -> block.copy(tabs = block.tabs.mapIndexed { tab, it -> it.copy(blocks = it.blocks.beforeLocks(path + tab, isOpen)) })

        else -> block
    }
}

/** The footnotes whose numbers stand only in parts behind a passcode that isn't given yet. */
fun List<Block>.lockedNotes(isOpen: (List<Int>) -> Boolean): Set<Int> = numbers(this) - numbers(beforeLocks(isOpen))

/** Every footnote's number that stands somewhere in [blocks]. */
private fun numbers(blocks: List<Block>): Set<Int> = blocks.flatMapTo(mutableSetOf()) { block ->
    block.ownWords().everySpan().filterIsInstance<Span.FootnoteRef>().map { it.number } + numbers(block.inside)
}
