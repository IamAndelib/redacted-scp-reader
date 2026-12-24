package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.LogField
import app.redacted.reader.model.LogLine
import app.redacted.reader.model.Span
import app.redacted.reader.model.isFact
import app.redacted.reader.model.named
import app.redacted.reader.model.plainText

/**
 * Finds the interviews and other recorded exchanges among [blocks]: runs of paragraphs that start with a bold
 * "Name:" or are a bracketed action, in which at least two people speak at least twice each. In a quote that is
 * enough ([framed]); elsewhere the run must also have its BEGIN and END markers, as the page's own text does not
 * otherwise say it is a recording.
 */
internal fun findLogs(blocks: List<Block>, framed: Boolean = false): List<Block> {
    val inner = blocks.flatMap { block ->
        when (block) {
            is Block.Quote -> quoteWithLogs(block)
            is Block.Collapsible -> listOf(block.copy(blocks = findLogs(block.blocks)))
            is Block.Tabs -> listOf(block.copy(tabs = block.tabs.map { it.copy(blocks = findLogs(it.blocks)) }))
            else -> listOf(block)
        }
    }
    val out = mutableListOf<Block>()
    var i = 0
    while (i < inner.size) {
        // The paragraph above can name the log only when it stands on its own, not as the end of a log before.
        val found = logAt(inner, i, framed, titled = i > 0 && out.lastOrNull() === inner[i - 1])
        if (found == null) {
            out += inner[i++]
        } else {
            if (found.title != null) out.removeAt(out.lastIndex)
            out += found.log
            i = found.end
        }
    }
    return out
}

/** A quote that holds a log keeps what stands around it, in quotes of their own; the log needs no frame. */
private fun quoteWithLogs(quote: Block.Quote): List<Block> {
    val inside = findLogs(quote.blocks, framed = true)
    if (inside.none { it is Block.Log }) return listOf(quote.copy(blocks = inside))
    val out = mutableListOf<Block>()
    val waiting = mutableListOf<Block>()
    fun flush() {
        if (waiting.isNotEmpty()) out += Block.Quote(waiting.toList())
        waiting.clear()
    }
    inside.forEach {
        if (it is Block.Log) {
            flush()
            out += it
        } else {
            waiting += it
        }
    }
    flush()
    return out
}

private class Found(val log: Block.Log, val end: Int, val title: String?)

/** One paragraph, read as a line of a log. */
private sealed interface Candidate {
    class Said(val speaker: String, val spans: List<Span>, val written: List<Span>) : Candidate
    class Action(val spans: List<Span>) : Candidate
    class Marker(val text: String, val begins: Boolean, val written: List<Span>) : Candidate
    class Plain(val spans: List<Span>) : Candidate

    /** A paragraph that names a part of the file; in a log's head it is a field, "Foreword:". */
    class Section(val said: Said) : Candidate

    /** An action without brackets; it can't begin a log, as it reads like any line in italics. */
    class Aside(val spans: List<Span>) : Candidate
}

private fun logAt(blocks: List<Block>, start: Int, framed: Boolean, titled: Boolean): Found? {
    val first = candidate(blocks[start]) ?: return null
    if (first is Candidate.Plain || first is Candidate.Aside || first is Candidate.Section) return null
    var end = start
    val run = mutableListOf<Candidate>()
    while (end < blocks.size) {
        val next = candidate(blocks[end]) ?: break
        // A paragraph without a name goes on from the speaker or field before it.
        val before = run.lastOrNull()
        if (next is Candidate.Plain && before !is Candidate.Said && before !is Candidate.Plain && before !is Candidate.Section) {
            break
        }
        // A part of the file only in the head, among the fields: after the log has begun it ends it.
        if (next is Candidate.Section && run.any { it !is Candidate.Said && it !is Candidate.Plain && it !is Candidate.Section }) break
        run += next
        end++
    }
    // Nor does it end with what begins the next one.
    while (run.lastOrNull().let { it is Candidate.Plain || it is Candidate.Aside || (it is Candidate.Marker && it.begins) }) {
        run.removeAt(run.lastIndex)
        end--
    }
    val counts = run.filterIsInstance<Candidate.Said>().groupingBy { it.speaker }.eachCount()
    val people = counts.filter { (name, times) -> times >= 2 && name.lowercase() !in FieldWords }
    if (people.size < 2) return null
    // Lines of someone who speaks once, after the conversation, stay outside: "Closing statement:".
    val lastSpoken = run.indexOfLast { it is Candidate.Said && it.speaker in people }
    var keep = run.size
    while (
        keep - 1 > lastSpoken &&
        run[keep - 1].let {
            (it is Candidate.Said && counts[it.speaker] == 1) ||
                it is Candidate.Plain ||
                it is Candidate.Aside ||
                (it is Candidate.Marker && it.begins)
        }
    ) {
        keep--
    }
    end -= run.size - keep
    val lines = run.subList(0, keep)
    if (!framed && !(lines.any { it is Candidate.Marker && it.begins } && lines.any { it is Candidate.Marker && !it.begins })) return null
    // Before the first marker or the first line of a speaker, "Label: value" lines say what the log is.
    val fields = mutableListOf<LogField>()
    var at = 0
    while (at < lines.size) {
        val line = lines[at]
        when {
            line is Candidate.Said && counts[line.speaker] == 1 && line.speaker !in people ->
                fields += line.asField()

            line is Candidate.Section -> fields += line.said.asField()

            line is Candidate.Plain && fields.isNotEmpty() ->
                fields[fields.lastIndex] = fields.last().let { it.copy(spans = it.spans + Span.Text(" ") + line.spans) }

            else -> break
        }
        at++
    }
    // A part of the file between the speakers: no log, the text stays as it is written.
    if (lines.drop(at).any { it is Candidate.Section }) return null
    var speaker: String? = null
    val logLines = lines.drop(at).map { line ->
        when (line) {
            is Candidate.Said -> LogLine.Said(line.speaker, line.spans, written = line.written).also { speaker = line.speaker }

            is Candidate.Action -> LogLine.Action(line.spans)

            is Candidate.Aside -> LogLine.Action(line.spans)

            is Candidate.Marker -> LogLine.Marker(line.text, line.written)

            is Candidate.Section -> error("checked above")

            // Only ever after a speaker: see above.
            is Candidate.Plain -> LogLine.Said(speaker ?: "", line.spans, continued = true)
        }
    }
    if (logLines.any { it is LogLine.Said && it.continued && it.speaker.isEmpty() }) return null
    val title = if (titled) blocks.getOrNull(start - 1)?.let(::titleOf) else null
    return Found(Block.Log(title, fields, logLines), end, title)
}

private fun candidate(block: Block): Candidate? {
    if (block !is Block.Paragraph) return null
    // The file's own parts, "Description:" or the line with its number, never start a log and never speak.
    if (block.named() != null || block.isFact()) return said(block.spans)?.let { Candidate.Section(it) }
    val text = block.spans.plainText().trim()
    if (text.isEmpty()) return null
    Markers.matchEntire(text)?.let { return Candidate.Marker(text, it.groupValues[1].lowercase() !in Ends, block.spans.asWritten()) }
    if (text.length > 2 && text.startsWith('[') && text.endsWith(']')) return Candidate.Action(block.spans)
    // All in italics or in round brackets, without a name: what happens, said by nobody.
    val aside = block.spans.singleOrNull() is Span.Italic || (text.length > 2 && text.startsWith('(') && text.endsWith(')'))
    if (aside && said(block.spans) == null) return Candidate.Aside(block.spans)
    return said(block.spans) ?: Candidate.Plain(block.spans)
}

private fun Candidate.Said.asField() = LogField(speaker, spans, written)

/** "Name: words", with the name in bold and the colon inside or just after it, maybe after a footnote's number. */
private fun said(spans: List<Span>): Candidate.Said? {
    val bold = spans.firstOrNull() as? Span.Bold ?: return null
    val label = bold.spans.plainText().trim()
    val marks = spans.drop(1).takeWhile { it is Span.FootnoteRef }
    val after = spans.drop(1 + marks.size)
    val next = (after.firstOrNull() as? Span.Text)?.text?.trimStart().orEmpty()
    val (name, rest) = when {
        label.endsWith(':') -> label.dropLast(1).trim() to after
        next.startsWith(':') -> label to listOf((after.first() as Span.Text).copy(text = next.drop(1))) + after.drop(1)
        else -> return null
    }
    if (name.isEmpty() || name.length > 40 || name.split(' ').size > 6 || name.first() in "[<(") return null
    val words = rest.toMutableList()
    (words.firstOrNull() as? Span.Text)?.let { words[0] = it.copy(text = it.text.trimStart()) }
    return Candidate.Said(name, words, (bold.spans + marks).nameAsWritten())
}

/** A bold line that names the log just above it: "Interview Log 0000-2". One with a link, a footnote or a mark stays a line. */
private fun titleOf(block: Block): String? {
    val bold = (block as? Block.Paragraph)?.spans?.singleOrNull() as? Span.Bold ?: return null
    if (bold.spans.asWritten().isNotEmpty() || bold.spans.any { it is Span.Text && it.marks.isNotEmpty() }) return null
    return bold.spans.plainText().trim().takeIf { it.length <= 80 && Named.containsMatchIn(it) && !Markers.matches(it) }
}

private val Markers = Regex("""[\[<(«{\-\s]*(begin|end|start|stop|resume|pause)(?![\p{L}\p{N}_])[^.]{0,40}""", RegexOption.IGNORE_CASE)
private val Ends = setOf("end", "stop", "pause")
private val Named = Regex(
    """(?<![\p{L}\p{N}_])(log|interview|transcript|transcription|recording|audio|video|interrogation|conversation|exchange)""" +
        """(?![\p{L}\p{N}_])""",
    RegexOption.IGNORE_CASE,
)

/** Labels that name a field of a record, not someone speaking. */
private val FieldWords = setOf(
    "input", "output", "setting", "settings", "result", "results", "note", "notes", "date", "time", "duration",
    "procedure", "effect", "effects", "item", "item #", "object class", "description", "addendum", "test", "location",
    "status", "analysis", "observation", "observations", "outcome", "conclusion", "summary", "purpose", "method",
    "materials", "foreword", "closing statement", "interviewed", "interviewer", "reason", "name", "age", "sex", "cause",
)
