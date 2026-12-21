package app.redacted.reader.model

/** Where the file's withheld parts start (their words or picture), in reading order: the ones the original can show. */
fun withheldParts(blocks: List<Block>): List<String> =
    blocks.flatMap { if (it is Block.Unsupported) listOfNotNull(it.hint) else withheldParts(it.inside) }
