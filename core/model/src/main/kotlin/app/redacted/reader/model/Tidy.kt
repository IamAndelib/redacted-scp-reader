package app.redacted.reader.model

/**
 * The page without doubled lines and gaps: empty paragraphs go, two rules in a row are one, and a rule right under a
 * heading goes (the heading is a break of its own). Inside folds, quotes and tabs too. No word changes.
 */
fun List<Block>.tidied(): List<Block> {
    val kept = mapNotNull { block ->
        when (block) {
            is Block.Paragraph -> block.takeUnless { it.spans.all(Span::isBlank) }
            is Block.Collapsible -> block.copy(blocks = block.blocks.tidied())
            is Block.Quote -> block.copy(blocks = block.blocks.tidied())
            is Block.Tabs -> block.copy(tabs = block.tabs.map { it.copy(blocks = it.blocks.tidied()) })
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
