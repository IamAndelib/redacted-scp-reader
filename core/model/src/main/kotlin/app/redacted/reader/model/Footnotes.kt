package app.redacted.reader.model

private const val MOST_WORDS = 5
private val Marks = Regex("""[.!?;:,\n]""")

/**
 * The words a footnote belongs to, from the text [before] its number: back to the last punctuation mark, at most five
 * words. Longer runs are cut at the front and start with "…".
 */
fun footnoteWords(before: String): String {
    val text = before.trimEnd().trimEnd { Marks.matches(it.toString()) }.trimEnd()
    val clause = text.substring(Marks.findAll(text).lastOrNull()?.range?.last?.plus(1) ?: 0).trim()
    val words = clause.split(Regex("\\s+")).filter { it.isNotEmpty() }
    return if (words.size > MOST_WORDS) "…" + words.takeLast(MOST_WORDS).joinToString(" ") else words.joinToString(" ")
}

/** Every footnote of an article by its number, also those inside quotes and folds. The first wins if two share one. */
fun footnotes(blocks: List<Block>): Map<Int, Footnote> = buildMap {
    fun walk(list: List<Block>) {
        list.forEach { block ->
            if (block is Block.Footnotes) block.notes.forEach { putIfAbsent(it.number, it) }
            walk(block.inside)
        }
    }
    walk(blocks)
}
