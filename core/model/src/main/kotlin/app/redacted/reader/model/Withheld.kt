package app.redacted.reader.model

/** Where the file's withheld parts start (their words or picture), in reading order: the ones the original can show. */
fun withheldParts(blocks: List<Block>): List<String> =
    blocks.flatMap { if (it is Block.Unsupported) listOfNotNull(it.hint) else withheldParts(it.inside) }

/** The sounds of the file, also those inside quotes and folds. */
fun framedSounds(blocks: List<Block>): List<Block.Sound> = blocks.flatMap { if (it is Block.Sound) listOf(it) else framedSounds(it.inside) }

/**
 * For a part the reader can't draw: how many such parts in a row start at [index] (they show as one), 0 if it belongs
 * to a run that started before it, null if it is something else.
 */
fun List<Block>.withheldAt(index: Int): Int? = when {
    this[index] !is Block.Unsupported -> null
    index > 0 && this[index - 1] is Block.Unsupported -> 0
    else -> drop(index).takeWhile { it is Block.Unsupported }.size
}
