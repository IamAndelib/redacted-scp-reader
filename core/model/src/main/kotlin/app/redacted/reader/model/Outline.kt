package app.redacted.reader.model

/** A part of an article with a name. [path] leads to its block: the place in the article, then the place in each fold. */
data class Section(val title: String, val path: List<Int>)

/** A paragraph that starts with the name of a section, taken apart. [title] is the name as it is written, with its links. */
data class NamedText(val name: String, val rest: List<Span>, val title: List<Span> = listOf(Span.Text(name)))

/** Most articles have no headings: they start a paragraph with a bold "Description:" instead. */
private val KnownName = Regex(
    """(?:(?:special|updated|revised|former|original|additional|supplementary) )*(?:containment procedures?|description|""" +
        "addend(?:um|a)|appendix|history|discovery|recovery|background|incident|interview|experiment|test|exploration|" +
        """document|note|update|summary|foreword|afterword|origin|acquisition)s?(?![\p{L}\p{N}_]).*""",
    RegexOption.IGNORE_CASE,
)
private const val LONGEST_NAME = 80

/** What folds are called before and after their name: "+ Interview Log 1", "[Open Addendum]". */
private val FoldMarks =
    Regex("""^[^\p{L}\p{N}]*(?:(?:open|show|access|view|display|click (?:here )?(?:to|for)) )*|[^\p{L}\p{N})]*$""", RegexOption.IGNORE_CASE)

/** The sections of an article, also those inside folds. */
fun outline(blocks: List<Block>): List<Section> = sections(blocks, emptyList())

private fun sections(blocks: List<Block>, above: List<Int>): List<Section> = blocks.flatMapIndexed { index, block ->
    val path = above + index
    fun section(title: String?) = listOfNotNull(title?.takeIf { it.isNotBlank() }?.let { Section(it, path) })
    when (block) {
        is Block.Heading -> section(block.spans.plainText().trim())

        is Block.Notice -> section(block.title.plainText().trim())

        is Block.Paragraph -> section(block.named()?.name)

        is Block.Collapsible -> section(knownName(block.showLabel.replace(FoldMarks, ""))) + sections(block.blocks, path)

        // A tab is reached by choosing it: its place is the tabs' place, then the tab's.
        is Block.Tabs -> block.tabs.flatMapIndexed { tab, shown ->
            listOfNotNull(knownName(shown.title)?.let { name -> Section(name, path + tab) }) + sections(shown.blocks, path + tab)
        }

        else -> emptyList()
    }
}

/** Null when the paragraph doesn't start with the name of a section. */
fun Block.Paragraph.named(): NamedText? {
    val first = spans.firstOrNull() as? Span.Bold ?: return null
    val name = knownName(first.spans.plainText()) ?: return null
    val title = first.spans.trimName()
    val rest = spans.drop(1).dropWhile { it == Span.LineBreak || (it is Span.Text && it.text.isSeparator()) }
    val start = rest.firstOrNull() as? Span.Text ?: return NamedText(name, rest, title)
    return NamedText(name, listOf(Span.Text(start.text.trimStart(':', ' ', '\u00A0', '\n'))) + rest.drop(1), title)
}

private val FactName = Regex("""(?:item|object|scp)\s*(?:#|no\.|number|class(?:ification)?)[^\p{L}\p{N}]*""", RegexOption.IGNORE_CASE)
private const val LONGEST_FACT = 160

/** Whether this is the line with the number or the class, as every file has. */
fun Block.Paragraph.isFact(): Boolean {
    val name = (spans.firstOrNull() as? Span.Bold)?.spans?.plainText()?.trim() ?: return false
    return FactName.matches(name) && spans.plainText().length <= LONGEST_FACT
}

/** Without the colon at the end, also when a link or another style is around it. */
private fun List<Span>.trimName(): List<Span> = dropLast(1) + listOfNotNull(
    when (val last = lastOrNull()) {
        is Span.Text -> last.copy(text = last.text.trimEnd(':', ' ', '\u00A0'))
        is Span.Bold -> last.copy(spans = last.spans.trimName())
        is Span.Italic -> last.copy(spans = last.spans.trimName())
        is Span.Strike -> last.copy(spans = last.spans.trimName())
        is Span.Underline -> last.copy(spans = last.spans.trimName())
        is Span.Link -> last.copy(spans = last.spans.trimName())
        is Span.Swap -> Span.Swap(last.shown.trimName(), last.under.trimName())
        else -> last
    },
)

private fun String.isSeparator() = all { it == ':' || it.isWhitespace() }

private fun knownName(text: String): String? =
    text.trim().trimEnd(':', ' ', '\u00A0').takeIf { it.length <= LONGEST_NAME && KnownName.matches(it) }
