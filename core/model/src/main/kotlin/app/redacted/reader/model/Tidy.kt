package app.redacted.reader.model

/**
 * The page without doubled lines and gaps: empty paragraphs go, two rules in a row are one, and a rule right under a
 * heading or a fold's heading goes (each is a break of its own), as does a rule at the very end (END OF FILE draws its
 * own). Inside folds, quotes, tabs, footnotes, clippings, list items and table cells too. No word changes.
 */
fun List<Block>.tidied(): List<Block> = tidy().dropLastWhile { it == Block.Divider }

private fun List<Block>.tidy(): List<Block> {
    val kept = mapNotNull { block ->
        when (block) {
            is Block.Paragraph -> block.takeUnless { it.spans.all(Span::isBlank) }
            is Block.Collapsible -> block.copy(blocks = block.blocks.tidy().dropWhile { it == Block.Divider })
            is Block.Quote -> block.copy(blocks = block.blocks.tidy())
            is Block.Notice -> block.copy(blocks = block.blocks.tidy())
            is Block.Framed -> block.copy(blocks = block.blocks.tidied())
            is Block.Tabs -> block.copy(tabs = block.tabs.map { it.copy(blocks = it.blocks.tidy()) })
            is Block.Footnotes -> block.copy(notes = block.notes.map { it.copy(more = it.more.tidy()) })
            is Block.Clipping -> block.copy(body = block.body.tidy())
            is Block.ListBlock -> block.copy(items = block.items.map { it.tidy() })
            is Block.Table -> block.copy(rows = block.rows.map { row -> row.map { it.copy(blocks = it.blocks.tidy()) } })
            else -> block
        }
    }
    return kept.filterIndexed { i, block ->
        block != Block.Divider || kept.getOrNull(i - 1).let { it != Block.Divider && it !is Block.Heading }
    }
}

/** Shows nothing: no letters, only space and line breaks. A footnote's number, a link or a part not understood shows. */
private fun Span.isBlank(): Boolean = when (this) {
    is Span.Text -> text.isBlank()
    Span.LineBreak -> true
    is Span.Bold -> spans.all { it.isBlank() }
    is Span.Italic -> spans.all { it.isBlank() }
    is Span.Strike -> spans.all { it.isBlank() }
    is Span.Underline -> spans.all { it.isBlank() }
    else -> false
}
