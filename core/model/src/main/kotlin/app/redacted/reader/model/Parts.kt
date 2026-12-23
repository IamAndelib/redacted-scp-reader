package app.redacted.reader.model

/** The block at which the [part] begins that a link names, counted from 0. Null when the file has no parts, or not this one. */
fun List<Block>.startOfPart(part: Int): Int? = if (part == 0) {
    0.takeIf { any { it is Block.Part } }
} else {
    indexOfFirst { it is Block.Part && it.number == part + 1 && !it.missing }.takeIf { it >= 0 }
}

/** One of the wiki's pages of a file: which [part], counted from 0, and where what the app can't draw starts on it. */
data class PageOfPart(val part: Int, val withheld: List<String>)

/** The page that holds the withheld part starting with [hint], else the first. */
fun pageWith(hint: String?, blocks: List<Block>): PageOfPart {
    val starts = listOf(0) + blocks.indices.filter { blocks[it] is Block.Part }
    val pages = starts.mapIndexed { part, start ->
        PageOfPart(part, withheldParts(blocks.subList(start, starts.getOrElse(part + 1) { blocks.size })))
    }
    return pages.firstOrNull { hint in it.withheld } ?: pages.first()
}
