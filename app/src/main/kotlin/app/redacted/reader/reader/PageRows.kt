package app.redacted.reader.reader

import app.redacted.reader.model.Block
import app.redacted.reader.model.isWarning

/** An open fold around a row of the page: where the fold is, and whether it warns (its band is striped then). */
internal data class FoldFrame(val path: List<Int>, val warns: Boolean)

/**
 * One item of the page's list. An open fold's blocks are items of their own, so opening it, or scrolling back past it,
 * builds one block at a time and never the whole fold in one frame.
 */
internal sealed interface PageRow {
    /** The way to it: its place in the article first, then in each fold. */
    val path: List<Int>

    /** The open folds around it, the outermost first. */
    val frames: List<FoldFrame>
    val key: String
}

/**
 * A block. [siblings] are the blocks of its fold or of the page, for those that look at their neighbors; [first] says
 * it is the first one shown there. A fold that is opened out as rows is [flat]: it draws its heading alone.
 */
internal data class BlockRow(
    override val path: List<Int>,
    val block: Block,
    val siblings: List<Block>,
    override val frames: List<FoldFrame>,
    val first: Boolean,
    val flat: Boolean = false,
) : PageRow {
    override val key get() = "b" + path.joinToString(".")
}

/** The bottom of an open fold's card. Its [frames] include the fold itself, the last one. */
internal data class FoldEnd(override val path: List<Int>, override val frames: List<FoldFrame>) : PageRow {
    override val key get() = "e" + path.joinToString(".")
}

/** Folds deeper than this inside one another draw their content themselves: the rows would be too narrow to tell. */
private const val DEEPEST_ROWS = 4

/** The rows of a page whose open folds are those [isOpen] says. */
internal fun pageRows(blocks: List<Block>, isOpen: (List<Int>) -> Boolean): List<PageRow> =
    buildList { addRows(blocks, emptyList(), emptyList(), isOpen) }

private fun MutableList<PageRow>.addRows(blocks: List<Block>, at: List<Int>, frames: List<FoldFrame>, isOpen: (List<Int>) -> Boolean) {
    var first = true
    blocks.forEachIndexed { index, block ->
        // Hidden ones keep their place: places and the outline count every block.
        if (blocks.hidden(index)) return@forEachIndexed
        val path = at + index
        val flat = block is Block.Collapsible && frames.size < DEEPEST_ROWS && isOpen(path)
        add(BlockRow(path, block, blocks, frames, first, flat))
        first = false
        if (flat) {
            val inside = frames + FoldFrame(path, isWarning(block.showLabel) || isWarning(block.hideLabel))
            addRows(block.blocks, path, inside, isOpen)
            add(FoldEnd(path, inside))
        }
    }
}

/** The row that shows the block at [path]: its own, or that of the closed fold or the tabs around it. Below 0 when there is none. */
internal fun List<PageRow>.rowOf(path: List<Int>): Int = indexOfLast { it is BlockRow && path.take(it.path.size) == it.path }
