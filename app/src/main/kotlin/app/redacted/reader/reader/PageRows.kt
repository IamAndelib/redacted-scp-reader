package app.redacted.reader.reader

import app.redacted.reader.model.Block
import app.redacted.reader.model.foldTitle

/** The open fold whose card a row of the page lies in: where the fold is, and what it looks like. */
internal data class FoldFrame(val path: List<Int>, val kind: FoldKind)

/**
 * One item of the page's list. An open fold's blocks are items of their own, so opening it, or scrolling back past it,
 * builds one block at a time and never the whole fold in one frame.
 */
internal sealed interface PageRow {
    /** The way to it: its place in the article first, then in each fold. */
    val path: List<Int>

    /** The card it lies in, that of the innermost open fold; null on the page itself. */
    val frame: FoldFrame?
    val key: String
}

/**
 * A block. [siblings] are the blocks of its fold or of the page, for those that look at their neighbors; [first] says
 * it is the first one shown in its piece of the card. A fold that is opened out as rows is [flat]: it draws its heading
 * alone. One that opened inside others has the page to itself, and [within] names those, the outermost first.
 */
internal data class BlockRow(
    override val path: List<Int>,
    val block: Block,
    val siblings: List<Block>,
    override val frame: FoldFrame?,
    val first: Boolean,
    val flat: Boolean = false,
    val within: List<String> = emptyList(),
) : PageRow {
    override val key get() = "b" + path.joinToString(".")
}

/**
 * Where an open fold's card is closed off: at its end, and above a fold that opened inside it. Below that one it goes on,
 * from an edge that is a [top].
 */
internal data class CardEdge(override val path: List<Int>, override val frame: FoldFrame, val top: Boolean) : PageRow {
    // The end has the fold's own way, the others that of the block they stand above: with the card's they are never the same.
    override val key get() = (if (top) "t" else "e") + path.joinToString(".") + "/" + frame.path.joinToString(".")
}

/** The rows of a page whose open folds are those [isOpen] says. */
internal fun pageRows(blocks: List<Block>, isOpen: (List<Int>) -> Boolean): List<PageRow> =
    buildList { addRows(blocks, emptyList(), null, emptyList(), isOpen) }

private fun MutableList<PageRow>.addRows(
    blocks: List<Block>,
    at: List<Int>,
    frame: FoldFrame?,
    within: List<String>,
    isOpen: (List<Int>) -> Boolean,
) {
    var first = true
    // Whether the card around these blocks was closed off for a fold inside it.
    var closed = false
    blocks.forEachIndexed { index, block ->
        // Hidden ones keep their place: places and the outline count every block.
        if (blocks.hidden(index)) return@forEachIndexed
        val path = at + index
        if (block is Block.Collapsible && block.blocks.isNotEmpty() && isOpen(path)) {
            if (frame != null && !closed) add(CardEdge(path, frame, top = false))
            closed = true
            add(BlockRow(path, block, blocks, null, first = false, flat = true, within))
            addRows(block.blocks, path, FoldFrame(path, block.kind), within + foldTitle(block.showLabel), isOpen)
        } else {
            if (frame != null && closed) {
                add(CardEdge(path, frame, top = true))
                first = true
            }
            closed = false
            add(BlockRow(path, block, blocks, frame, first))
            first = false
        }
    }
    if (frame != null && !closed) add(CardEdge(at, frame, top = false))
}

/** The row that shows the block at [path]: its own, or that of the closed fold or the tabs around it. Below 0 when there is none. */
internal fun List<PageRow>.rowOf(path: List<Int>): Int = indexOfLast { it is BlockRow && path.take(it.path.size) == it.path }
