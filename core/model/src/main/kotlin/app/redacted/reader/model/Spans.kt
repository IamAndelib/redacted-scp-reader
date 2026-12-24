package app.redacted.reader.model

/** The spans that this one holds. */
private val Span.inside: List<Span>
    get() = when (this) {
        is Span.Bold -> spans
        is Span.Italic -> spans
        is Span.Strike -> spans
        is Span.Underline -> spans
        is Span.Link -> spans
        is Span.Swap -> shown + under
        is Span.Text, is Span.FootnoteRef, Span.LineBreak, Span.Unsupported -> emptyList()
    }

/** Each span and every one in it, in their order. */
internal fun List<Span>.everySpan(): Sequence<Span> = asSequence().flatMap { sequenceOf(it) + it.inside.everySpan() }

/** The words a block has itself, without those of the blocks in it. */
internal fun Block.ownWords(): List<Span> = when (this) {
    is Block.Heading -> spans

    is Block.Paragraph -> spans

    is Block.Notice -> title

    is Block.Image -> caption

    is Block.Compare -> caption

    is Block.PictureRow -> caption

    is Block.Footnotes -> notes.flatMap { it.spans }

    is Block.Log -> fields.flatMap { it.written + it.spans } + lines.flatMap { it.ownWords() }

    is Block.Clipping -> masthead + subtitle + dateline.flatten() + headlines.flatten()

    is Block.Quote, is Block.Framed, is Block.ListBlock, is Block.Table, is Block.Collapsible, is Block.Tabs, is Block.ClassBar,
    is Block.Code, is Block.Video, is Block.Sound, is Block.Footage, is Block.Live,
    is Block.Part, Block.Contents, is Block.Unsupported, Block.Divider,
    -> emptyList()
}

private fun LogLine.ownWords(): List<Span> = when (this) {
    is LogLine.Said -> written + spans
    is LogLine.Action -> spans
    is LogLine.Marker -> written
}
