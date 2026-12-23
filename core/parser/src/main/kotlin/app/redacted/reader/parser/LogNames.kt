package app.redacted.reader.parser

import app.redacted.reader.model.Span
import app.redacted.reader.model.mapText
import app.redacted.reader.model.plainText

/**
 * A name or marker of a log as the page writes it: its words, links, footnote
 * numbers and words that change at a touch, without the look they had.
 * Empty when it holds only words, as its plain text then says it all.
 */
internal fun List<Span>.asWritten(): List<Span> {
    val parts = flat().dropWhile(Span::isBlank).dropLastWhile(Span::isBlank)
    return if (parts.any { it is Span.Link || it is Span.FootnoteRef || it is Span.Swap }) parts else emptyList()
}

/** A speaker's name or a field's label as the page writes it, without the colon after it. */
internal fun List<Span>.nameAsWritten(): List<Span> {
    val parts = asWritten().toMutableList()
    val last = parts.indexOfLast { it !is Span.FootnoteRef && !it.isBlank() }
    if (last < 0) return parts
    val bare = listOf(parts[last]).mapText { it.trimEnd().removeSuffix(":").trimEnd() }.single()
    if (bare.isBlank()) parts.removeAt(last) else parts[last] = bare
    // Again, for a space that stood before the colon.
    return parts.asWritten()
}

/** The parts one after the other, bold and the like taken off; each piece of a link's words is a link of its own. */
private fun List<Span>.flat(): List<Span> = flatMap { span ->
    when (span) {
        is Span.Bold -> span.spans.flat()
        is Span.Italic -> span.spans.flat()
        is Span.Strike -> span.spans.flat()
        is Span.Underline -> span.spans.flat()
        is Span.Link -> span.spans.flat().map { if (it is Span.Text) Span.Link(span.href, listOf(it)) else it }
        is Span.Text, is Span.Swap, is Span.FootnoteRef, Span.LineBreak, Span.Unsupported -> listOf(span)
    }
}

private fun Span.isBlank() = this !is Span.FootnoteRef && listOf(this).plainText().isBlank()
