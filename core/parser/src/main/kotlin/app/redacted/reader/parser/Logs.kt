package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.LogField
import app.redacted.reader.model.LogLine
import app.redacted.reader.model.Span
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
        val found = logAt(inner, i, framed)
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
    inside.forEach { if (it is Block.Log) { flush(); out += it } else waiting += it }
    flush()
    return out
}

private class Found(val log: Block.Log, val end: Int, val title: String?)

/** One paragraph, read as a line of a log. */
private sealed interface Candidate {
    class Said(val speaker: String, val spans: List<Span>) : Candidate
    class Action(val spans: List<Span>) : Candidate
    class Marker(val text: String, val begins: Boolean) : Candidate
    class Plain(val spans: List<Span>) : Candidate
    /** An action without brackets; it can't begin a log, as it reads like any line in italics. */
    class Aside(val spans: List<Span>) : Candidate
}

private fun logAt(blocks: List<Block>, start: Int, framed: Boolean): Found? {
    val first = candidate(blocks[start]) ?: return null
    if (first is Candidate.Plain || first is Candidate.Aside) return null
    var end = start
    val run = mutableListOf<Candidate>()
    while (end < blocks.size) {
        val next = candidate(blocks[end]) ?: break
        // A paragraph without a name goes on from the speaker or field before it.
        if (next is Candidate.Plain && run.lastOrNull().let { it !is Candidate.Said && it !is Candidate.Plain }) break
        run += next
        end++
    }
    while (run.lastOrNull().let { it is Candidate.Plain || it is Candidate.Aside }) { run.removeAt(run.lastIndex); end-- }
    val counts = run.filterIsInstance<Candidate.Said>().groupingBy { it.speaker }.eachCount()
    val people = counts.filter { (name, times) -> times >= 2 && name.lowercase() !in FieldWords }
    if (people.size < 2) return null
    // Lines of someone who speaks once, after the conversation, stay outside: "Closing statement:".
    val lastSpoken = run.indexOfLast { it is Candidate.Said && it.speaker in people }
    var keep = run.size
    while (keep - 1 > lastSpoken && run[keep - 1].let { it is Candidate.Said && counts[it.speaker] == 1 || it is Candidate.Plain || it is Candidate.Aside }) keep--
    end -= run.size - keep
    val lines = run.subList(0, keep)
    if (!framed && !(lines.any { it is Candidate.Marker && it.begins } && lines.any { it is Candidate.Marker && !it.begins })) return null
    // Before the first marker or the first line of a speaker, "Label: value" lines say what the log is.
    val fields = mutableListOf<LogField>()
    var at = 0
    while (at < lines.size) {
        val line = lines[at]
        when {
            line is Candidate.Said && counts[line.speaker] == 1 && line.speaker !in people -> fields += LogField(line.speaker, line.spans)
            line is Candidate.Plain && fields.isNotEmpty() -> fields[fields.lastIndex] = fields.last().let { it.copy(spans = it.spans + Span.Text(" ") + line.spans) }
            else -> break
        }
        at++
    }
    var speaker: String? = null
    val logLines = lines.drop(at).map { line ->
        when (line) {
            is Candidate.Said -> LogLine.Said(line.speaker, line.spans).also { speaker = line.speaker }
            is Candidate.Action -> LogLine.Action(line.spans)
            is Candidate.Aside -> LogLine.Action(line.spans)
            is Candidate.Marker -> LogLine.Marker(line.text)
            // Only ever after a speaker: see above.
            is Candidate.Plain -> LogLine.Said(speaker ?: "", line.spans, continued = true)
        }
    }
    if (logLines.any { it is LogLine.Said && it.continued && it.speaker.isEmpty() }) return null
    val title = blocks.getOrNull(start - 1)?.let(::titleOf)
    return Found(Block.Log(title, fields, logLines), end, title)
}

private fun candidate(block: Block): Candidate? {
    if (block !is Block.Paragraph) return null
    val text = block.spans.plainText().trim()
    if (text.isEmpty()) return null
    Markers.matchEntire(text)?.let { return Candidate.Marker(text, it.groupValues[1].lowercase() !in Ends) }
    if (text.length > 2 && text.startsWith('[') && text.endsWith(']')) return Candidate.Action(block.spans)
    // All in italics or in round brackets, without a name: what happens, said by nobody.
    val aside = block.spans.singleOrNull() is Span.Italic || text.length > 2 && text.startsWith('(') && text.endsWith(')')
    if (aside && said(block.spans) == null) return Candidate.Aside(block.spans)
    return said(block.spans) ?: Candidate.Plain(block.spans)
}

/** "Name: words", with the name in bold and the colon inside or just after it. */
private fun said(spans: List<Span>): Candidate.Said? {
    val bold = spans.firstOrNull() as? Span.Bold ?: return null
    val label = bold.spans.plainText().trim()
    val (name, rest) = when {
        label.endsWith(':') -> label.dropLast(1).trim() to spans.drop(1)
        (spans.getOrNull(1) as? Span.Text)?.text?.trimStart()?.startsWith(':') == true ->
            label to listOf(Span.Text((spans[1] as Span.Text).text.trimStart().drop(1))) + spans.drop(2)
        else -> return null
    }
    if (name.isEmpty() || name.length > 40 || name.split(' ').size > 6 || name.first() in "[<(") return null
    val words = rest.toMutableList()
    (words.firstOrNull() as? Span.Text)?.let { words[0] = Span.Text(it.text.trimStart()) }
    return Candidate.Said(name, words)
}

/** A bold line that names the log just above it: "Interview Log 0000-2". */
private fun titleOf(block: Block): String? {
    val bold = (block as? Block.Paragraph)?.spans?.singleOrNull() as? Span.Bold ?: return null
    return bold.spans.plainText().trim().takeIf { it.length <= 80 && Named.containsMatchIn(it) }
}

private val Markers = Regex("""[\[<(«{\-\s]*(begin|end|start|stop|resume|pause)\b[^.]{0,40}""", RegexOption.IGNORE_CASE)
private val Ends = setOf("end", "stop", "pause")
private val Named = Regex("""\b(log|interview|transcript|transcription|recording|audio|video|interrogation|conversation|exchange)\b""", RegexOption.IGNORE_CASE)

/** Labels that name a field of a record, not someone speaking. */
private val FieldWords = setOf(
    "input", "output", "setting", "settings", "result", "results", "note", "notes", "date", "time", "duration",
    "procedure", "effect", "effects", "item", "item #", "object class", "description", "addendum", "test", "location",
    "status", "analysis", "observation", "observations", "outcome", "conclusion", "summary", "purpose", "method",
    "materials", "foreword", "closing statement", "interviewed", "interviewer", "reason", "name", "age", "sex", "cause",
)
