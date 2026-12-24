package app.redacted.reader.model

/** Every word of a block, with those of the blocks in it, without formatting. What can't be read as text is empty. */
fun Block.plainText(): String = when (this) {
    is Block.Heading -> spans.plainText()

    is Block.Paragraph -> spans.plainText()

    is Block.Image -> caption.plainText()

    is Block.Compare -> caption.plainText()

    is Block.PictureRow -> caption.plainText()

    is Block.Quote -> blocks.plainText()

    is Block.Notice -> "${title.plainText()} ${blocks.plainText()}"

    is Block.Framed -> blocks.plainText()

    is Block.ListBlock -> items.flatten().plainText()

    is Block.Table -> rows.flatten().flatMap { it.blocks }.plainText()

    is Block.Collapsible -> blocks.plainText()

    is Block.Tabs -> tabs.flatMap { it.blocks }.plainText()

    is Block.Code -> text

    is Block.Footnotes -> notes.joinToString("\n") { it.spans.plainText() }

    is Block.Log -> words()

    is Block.Clipping -> headText() + "\n" + body.plainText()

    Block.Divider, is Block.Unsupported, is Block.ClassBar, is Block.Video, is Block.Sound, is Block.Footage, is Block.Live,
    is Block.Part, Block.Contents,
    -> ""
}

@JvmName("plainTextOfBlocks")
fun List<Block>.plainText(): String = joinToString("\n") { it.plainText() }
