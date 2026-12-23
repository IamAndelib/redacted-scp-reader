package app.redacted.reader.model

private val Warnings = Regex(
    """(?<![\p{L}\p{N}_])(DO NOT|WARNING|RESTRICTED|CLASSIFIED|CLEARANCE|AUTHORI[SZ]ED|MEMETIC|""" +
        """(COGNITO|INFOHAZARD|HAZARD|DANGER)[\p{L}\p{N}_]*|CAUTION|LEVEL [0-9])(?![\p{L}\p{N}_])""",
)
private val Bracketed = Regex("""^\s*[<\[].*(?<![\p{L}\p{N}_])ACCESS(?![\p{L}\p{N}_]).*[>\]]\s*$""")

/** Whether a fold's label warns the reader off, so the fold should look like it. */
fun isWarning(label: String): Boolean = label.uppercase().let { Warnings.containsMatchIn(it) || Bracketed.matches(it) }

private val Sign = Regex("""^\s*(\[[+\-]]|[+\-▸▶►▼▾»]+)\s+""")

/** The label without the + or − the page put in front of it: the fold draws its own. */
fun foldTitle(label: String): String = label.replaceFirst(Sign, "").ifBlank { label }

/** What a fold holds, for the line under its label. */
data class FoldContents(val words: Int = 0, val pictures: Int = 0, val tables: Int = 0)

fun foldContents(blocks: List<Block>): FoldContents = blocks.fold(FoldContents()) { sum, block -> sum + contents(block) }

private operator fun FoldContents.plus(other: FoldContents) =
    FoldContents(words + other.words, pictures + other.pictures, tables + other.tables)

private fun List<Span>.words(): Int = plainText().split(Regex("\\s+")).count { it.isNotBlank() }

private fun contents(block: Block): FoldContents = when (block) {
    is Block.Heading -> FoldContents(block.spans.words())

    is Block.Paragraph -> FoldContents(block.spans.words())

    is Block.Image -> FoldContents(block.caption.words(), pictures = 1)

    is Block.Quote -> foldContents(block.blocks)

    is Block.ListBlock -> foldContents(block.items.flatten())

    is Block.Table -> foldContents(block.rows.flatten().flatMap { it.blocks }).let { it.copy(tables = it.tables + 1) }

    is Block.Collapsible -> foldContents(block.blocks)

    // Tables in lists side by side read as lists.
    is Block.Tabs -> foldContents(block.tabs.flatMap { it.blocks }).let { if (block.columns) it.copy(tables = 0) else it }

    is Block.Code -> FoldContents(block.text.split(Regex("\\s+")).count { it.isNotBlank() })

    is Block.Footnotes -> FoldContents(block.notes.sumOf { it.spans.words() })

    is Block.Clipping -> FoldContents(block.headText().split(Regex("\\s+")).count { it.isNotBlank() }) + foldContents(block.body)

    is Block.Log -> FoldContents(block.plainText().split(Regex("\\s+")).count { it.isNotBlank() })

    is Block.ClassBar, Block.Divider, is Block.Unsupported, is Block.Video, is Block.Sound, is Block.Part -> FoldContents()
}
