package app.redacted.reader.model

/**
 * The way to the words a link to [mark] leads to, as in [Section.path]. The start of a page behind a tab is that tab. What
 * lies in a table, a footnote or a clipping is found by the whole of it. Null when the page has no such mark.
 */
fun List<Block>.placeOf(mark: String): List<Int>? = placeOf(mark, emptyList())

private fun List<Block>.placeOf(mark: String, above: List<Int>): List<Int>? =
    withIndex().firstNotNullOfOrNull { (index, block) -> block.placeOf(mark, above + index) }

private fun Block.placeOf(mark: String, here: List<Int>): List<Int>? = when {
    ownWords().hold(mark) -> here

    this is Block.Collapsible -> blocks.placeOf(mark, here)

    this is Block.Quote -> blocks.placeOf(mark, here)

    this is Block.Notice -> blocks.placeOf(mark, here)

    this is Block.Framed -> blocks.placeOf(mark, here)

    this is Block.ListBlock -> items.placeInParts(mark, here)

    this is Block.Tabs -> tabs.map { it.blocks }.placeInParts(mark, here)?.let {
        if (it.drop(here.size + 1) ==
            listOf(0)
        ) {
            it.dropLast(1)
        } else {
            it
        }
    }

    this is Block.Table -> here.takeIf { rows.flatten().any { it.blocks.placeOf(mark) != null } }

    this is Block.Footnotes -> here.takeIf { notes.any { it.more.placeOf(mark) != null } }

    this is Block.Clipping -> here.takeIf { body.placeOf(mark) != null }

    else -> null
}

private fun List<List<Block>>.placeInParts(mark: String, here: List<Int>): List<Int>? =
    withIndex().firstNotNullOfOrNull { (part, blocks) -> blocks.placeOf(mark, here + part) }

private fun List<Span>.hold(mark: String) = everySpan().any { it is Span.Text && mark in it.marks }
