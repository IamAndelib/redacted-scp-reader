package app.redacted.reader.model

private const val MOST = 5

/** Files that this one links to, in their order. Only numbered ones: nothing tells a tale from a page about the wiki. */
fun namedFiles(article: Article): List<String> = links(article.blocks)
    .mapNotNull { (linkTarget(it) as? LinkTarget.File)?.slug }
    .filter { it != article.slug && fileNumber(it) != null }
    .distinct().take(MOST).toList()

private fun links(blocks: List<Block>): Sequence<String> = blocks.asSequence().flatMap { block ->
    when (block) {
        is Block.Heading -> links(block.spans)
        is Block.Notice -> links(block.title) + links(block.blocks)
        is Block.Paragraph -> if (block.isPreviousAndNext()) emptySequence() else links(block.spans)
        is Block.Image -> links(block.caption)
        is Block.Compare -> links(block.caption)
        is Block.PictureRow -> links(block.caption)
        is Block.Footnotes -> block.notes.asSequence().flatMap { links(it.spans) }
        else -> links(block.inside)
    }
}

@JvmName("linksInSpans")
private fun links(spans: List<Span>): Sequence<String> = spans.asSequence().flatMap { span ->
    when (span) {
        is Span.Link -> sequenceOf(span.href)
        is Span.Bold -> links(span.spans)
        is Span.Italic -> links(span.spans)
        is Span.Strike -> links(span.spans)
        is Span.Underline -> links(span.spans)
        is Span.Swap -> links(span.shown + span.under)
        is Span.Text, is Span.FootnoteRef, Span.LineBreak, Span.Unsupported -> emptySequence()
    }
}

/** The line at the end of most files: « SCP-172 | SCP-173 | SCP-174 ». */
private fun Block.Paragraph.isPreviousAndNext(): Boolean {
    val text = spans.plainText().trim()
    return '|' in text && (text.startsWith("«") || text.startsWith("<<") || text.endsWith("»") || text.endsWith(">>"))
}
