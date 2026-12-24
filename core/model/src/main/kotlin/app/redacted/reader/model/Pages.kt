package app.redacted.reader.model

/** One of the pages an article keeps behind tabs: the way to it, and how many words it holds. */
data class TabPage(val path: List<Int>, val words: Int)

/**
 * The pages behind this article's tabs. Lists side by side are no pages, and those in a fold don't count: a fold is
 * something extra that nobody has to open.
 */
fun tabPages(blocks: List<Block>): List<TabPage> = pagesIn(blocks, emptyList())

private fun pagesIn(blocks: List<Block>, above: List<Int>): List<TabPage> = blocks.flatMapIndexed { index, block ->
    val path = above + index
    when (block) {
        is Block.Tabs -> if (block.columns) {
            emptyList()
        } else {
            block.tabs.flatMapIndexed { tab, (_, inside) -> listOf(TabPage(path + tab, words(inside))) + pagesIn(inside, path + tab) }
        }

        is Block.Quote -> pagesIn(block.blocks, path)

        is Block.Framed -> pagesIn(block.blocks, path)

        else -> emptyList()
    }
}

/** Those the reader hasn't opened; what lies in one of them isn't counted again. */
fun List<TabPage>.unopened(isOpened: (List<Int>) -> Boolean): List<TabPage> {
    val closed = filterNot { isOpened(it.path) }
    return closed.filter { page -> closed.none { it.path.size < page.path.size && page.path.take(it.path.size) == it.path } }
}

/** How long these take to read. */
fun List<TabPage>.minutes(): Int = minutes(sumOf { it.words })

/**
 * What share of an article is read, from 0 to 1, when the block at [index] is read up to [part]. [before] is [wordsBefore]
 * of the article; the pages still [unopened] aren't read, however far down the reader is.
 */
fun readShare(before: List<Int>, unopened: List<TabPage>, index: Int, part: Float): Float {
    val total = before.last()
    if (total == 0) return 1f
    val block = index.coerceIn(0, before.lastIndex)
    val above = before[block] - unopened.filter { it.path.first() < block }.sumOf { it.words }
    val here = if (block ==
        before.lastIndex
    ) {
        0
    } else {
        before[block + 1] - before[block] - unopened.filter { it.path.first() == block }.sumOf { it.words }
    }
    return ((above + here * part.coerceIn(0f, 1f)) / total).coerceIn(0f, 1f)
}
