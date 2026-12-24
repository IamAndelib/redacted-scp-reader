package app.redacted.reader.model

private val Numbered = Regex("""scp-(\d{2,5}(?:-[a-z0-9]{1,4})*)""")

/** A number of a branch in another language, such as scp-es-090. */
private val Branch = Regex("""scp-[a-z]{2,3}(?:-[a-z]{2})?-\d{2,5}(?:-[a-z0-9]{1,4})*""")

/** The number of a file by its address, such as 173 or 3000-J. Null for pages that go by a name. */
fun fileNumber(slug: String): String? = Numbered.matchEntire(slug)?.run { groupValues[1].uppercase() }

/** How many numbers lie from one file to another: 1 for the next. Null if either goes by a name or has a suffix. */
fun steps(from: String, to: String): Int? {
    val (a, b) = listOf(from, to).map { fileNumber(it)?.toIntOrNull() ?: return null }
    return b - a
}

/** What a file is called before its page is there. */
fun fileName(slug: String): String = fileNumber(slug)?.let { "SCP-$it" }
    ?: Branch.matchEntire(slug)?.run { value.uppercase() }
    ?: slug.replace('-', ' ').replaceFirstChar { it.uppercase() }

/** The pictures of an article, also those inside quotes and folds. */
fun pictures(blocks: List<Block>): List<Block.Image> = blocks.flatMap { if (it is Block.Image) listOf(it) else pictures(it.inside) }

/** The class bars of an article, also those inside quotes and folds. */
fun classBars(blocks: List<Block>): List<Block.ClassBar> = blocks.flatMap { if (it is Block.ClassBar) listOf(it) else classBars(it.inside) }

/** The blocks that this one holds. */
internal val Block.inside: List<Block>
    get() = when (this) {
        is Block.Quote -> blocks

        is Block.Notice -> blocks

        is Block.Framed -> blocks

        is Block.Compare -> listOf(first, second)

        is Block.PictureRow -> pictures

        is Block.Collapsible -> blocks

        is Block.ListBlock -> items.flatten()

        is Block.Table -> rows.flatten().flatMap { it.blocks }

        is Block.Tabs -> tabs.flatMap { it.blocks }

        is Block.Footnotes -> notes.flatMap { it.more }

        is Block.Clipping -> body

        is Block.Heading, is Block.Paragraph, is Block.Image, is Block.Code, Block.Divider,
        is Block.Unsupported, is Block.ClassBar, is Block.Log, is Block.Video, is Block.Sound, is Block.Footage, is Block.Live,
        is Block.Part, Block.Contents,
        -> emptyList()
    }
