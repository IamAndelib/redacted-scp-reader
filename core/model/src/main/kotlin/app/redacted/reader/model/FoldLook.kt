package app.redacted.reader.model

private val Warnings = Regex(
    """(?<![\p{L}\p{N}_])(DO NOT|WARNING|RESTRICTED|CLASSIFIED|CLEARANCE|AUTHORI[SZ]ED|MEMETIC|""" +
        """(COGNITO|INFOHAZARD|HAZARD|DANGER)[\p{L}\p{N}_]*|CAUTION|LEVEL [0-9])(?![\p{L}\p{N}_])""",
)
private val Bracketed = Regex("""^\s*[<\[].*(?<![\p{L}\p{N}_])ACCESS(?![\p{L}\p{N}_]).*[>\]]\s*$""")

/** Whether a fold's label warns the reader off, so the fold should look like it. */
fun isWarning(label: String): Boolean = label.uppercase().let { Warnings.containsMatchIn(it) || Bracketed.matches(it) }

private val Credentials = Regex(
    """(?<![\p{L}\p{N}])(CREDENTIALS?|LOG-?IN|PASS[ -]?(WORD|CODE|PHRASE)S?)(?![\p{L}\p{N}])|(^[^\p{L}]*|PLEASE )(LOG|SIGN) IN(?![\p{L}\p{N}])""",
)
private val Closes = Regex("""^[^\p{L}]*((LOG|SIGN)[ -]?(OUT|OFF)|CLOSE|CLOSING|HIDE|COLLAPSE|RETURN)(?![\p{L}])""")

/** Whether the fold plays a login: there is a form in front of it, or its label asks for credentials. */
val Block.Collapsible.asksLogin: Boolean get() = login != null || passcode != null || asksLogin(showLabel)

/** Whether a fold's label asks the reader to log in. */
fun asksLogin(label: String): Boolean = Credentials.containsMatchIn(label.uppercase())

/** Whether the fold should look like something the reader is kept from. */
val Block.Collapsible.warns: Boolean get() = asksLogin || isWarning(showLabel) || isWarning(hideLabel)

/** What the page answers to a login, such as a welcome or a refusal; null when its label only closes the fold. */
val Block.Collapsible.answer: String?
    get() = hideLabel.takeUnless {
        it.none(Char::isLetterOrDigit) || Closes.containsMatchIn(it.uppercase()) ||
            foldTitle(it) == foldTitle(showLabel)
    }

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

    is Block.Compare -> FoldContents(block.caption.words(), pictures = 2)

    is Block.PictureRow -> FoldContents(block.caption.words(), pictures = block.pictures.size)

    is Block.Quote -> foldContents(block.blocks)

    is Block.Notice -> foldContents(listOf(Block.Heading(1, block.title)) + block.blocks)

    is Block.Framed -> foldContents(block.blocks)

    is Block.ListBlock -> foldContents(block.items.flatten())

    is Block.Table -> foldContents(block.rows.flatten().flatMap { it.blocks }).let { it.copy(tables = it.tables + 1) }

    // What a lock hides isn't told before it opens.
    is Block.Collapsible -> if (block.passcode != null) FoldContents() else foldContents(block.blocks)

    // Tables in lists side by side read as lists.
    is Block.Tabs -> foldContents(block.tabs.flatMap { it.blocks }).let { if (block.columns) it.copy(tables = 0) else it }

    is Block.Code -> FoldContents(block.text.split(Regex("\\s+")).count { it.isNotBlank() })

    is Block.Footnotes -> FoldContents(block.notes.sumOf { it.spans.words() })

    is Block.Clipping -> FoldContents(block.headText().split(Regex("\\s+")).count { it.isNotBlank() }) + foldContents(block.body)

    is Block.Log -> FoldContents(block.plainText().split(Regex("\\s+")).count { it.isNotBlank() })

    is Block.ClassBar, Block.Divider, is Block.Unsupported, is Block.Video, is Block.Sound, is Block.Footage, is Block.Live,
    is Block.Part, Block.Contents,
    -> FoldContents()
}
