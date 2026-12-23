package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.FileLink
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.Span
import app.redacted.reader.model.linkTarget
import org.jsoup.nodes.Element

/** The file before and after a page, and its [blocks] without the line that named them. */
internal data class Neighbours(val previous: FileLink?, val next: FileLink?, val blocks: List<Block>)

/**
 * Takes the line at the end of a page that leads on, such as `« SCP-0099 | SCP-0100 | SCP-0101 »` or
 * `Continued in part two >>`, out of its [blocks]. A side counts when it is an arrow and one link to a wiki page, nothing
 * else; what lies between them (a hub) stays as a line of its own, unless it only names the page itself ([title]: the
 * reader's bar names it). A copy of the line at the top stays, to lead on before reading. A line that isn't quite that
 * stays as it is.
 */
internal fun neighbours(blocks: List<Block>, title: String): Neighbours {
    val none = Neighbours(null, null, blocks)
    val at = blocks.indexOfLast { it is Block.Paragraph }
    if (at < 0 || blocks.drop(at + 1).any { !it.isEndMatter() }) return none
    val line = blocks[at] as Block.Paragraph
    // "||" is a bar too.
    val parts = parts(line.spans)?.filterNot { it.isBlank() }?.takeIf { it.isNotEmpty() } ?: return none
    val first = parts.first()
    val last = parts.last()
    val before = BEFORE.containsMatchIn(first.text)
    val after = AFTER.containsMatchIn(last.text)
    if (parts.size == 1 && before == after) return none
    val previous = if (before) side(first, BEFORE) ?: return none else null
    val next = if (after) side(last, AFTER) ?: return none else null
    if (previous == null && next == null) return none
    val middle = parts.drop(if (previous != null) 1 else 0).dropLast(if (next != null) 1 else 0)
    val rest = blocks.mapIndexedNotNull { i, block -> if (i == at) hub(middle, title) else block }
    return Neighbours(previous, next, rest)
}

/**
 * The strip with arrows that some pages end with, as the line it stands for: the file before, a hub, and the file after.
 * A side that leads nowhere is left out. If it says more than its links, it is read as it stands, without the arrows.
 */
internal fun WikidotParser.leadingOn(strip: Element): List<Block> {
    val links = strip.select("a")
    if (strip.shownText() != links.joinToString(" ") { it.shownText() }) {
        return blocks(strip.clone().apply { select(".earthworm__inner").remove() })
    }
    val sides = links.filter { it.text().any(Char::isLetterOrDigit) }.map { link ->
        val words = spans(listOf(link))
        when {
            link.parents().any { it.hasClass("earthworm__previous") } -> listOf(Span.Text("« ")) + words
            link.parents().any { it.hasClass("earthworm__next") } -> words + Span.Text(" »")
            else -> words
        }
    }
    return sides.reduceOrNull { all, next -> all + Span.Text(" | ") + next }?.let { listOf(Block.Paragraph(it)) }.orEmpty()
}

/** What may follow the line: the page's notes and boxes, no more of its text. */
private fun Block.isEndMatter() = this == Block.Divider || this is Block.Footnotes || this is Block.Collapsible || this is Block.Tabs

/** One part of the line, between bars: its links, and its words outside them. */
private class Part(val tokens: List<Span>) {
    val text = tokens.filterIsInstance<Span.Text>().joinToString("") { it.text }
    val links = tokens.filterIsInstance<Span.Link>()

    fun isBlank() = links.isEmpty() && text.isBlank()
}

/** The line cut at its bars, with bold and italics let go; null when it holds anything but words and links. */
private fun parts(spans: List<Span>): List<Part>? {
    val tokens = flat(spans) ?: return null
    val parts = mutableListOf(mutableListOf<Span>())
    tokens.forEach { token ->
        if (token is Span.Text) {
            token.text.split('|').forEachIndexed { i, piece ->
                if (i > 0) parts.add(mutableListOf())
                parts.last().add(Span.Text(piece))
            }
        } else {
            parts.last().add(token)
        }
    }
    return parts.map(::Part)
}

private fun flat(spans: List<Span>): List<Span>? = spans.flatMap { span ->
    when (span) {
        is Span.Text, is Span.Link -> listOf(span)
        Span.LineBreak -> listOf(Span.Text(" "))
        is Span.Bold -> flat(span.spans) ?: return null
        is Span.Italic -> flat(span.spans) ?: return null
        is Span.Underline -> flat(span.spans) ?: return null
        else -> return null
    }
}

/** A side of the line: its arrow and one link to a page of the wiki, and not a word more. */
private fun side(part: Part, arrow: Regex): FileLink? {
    val link = part.links.singleOrNull() ?: return null
    if (part.text.replace(arrow, "").any(Char::isLetterOrDigit)) return null
    val target = linkTarget(link.href) as? LinkTarget.File ?: return null
    return FileLink(target.slug, words(link.spans).trim()).takeIf { it.name.isNotEmpty() }
}

/** What lies between the sides, as a line of its own; null when it has no words or only names the page itself. */
private fun hub(middle: List<Part>, title: String): Block.Paragraph? {
    val spans = middle.flatMapIndexed { i, part -> (if (i > 0) listOf(Span.Text(" | ")) else emptyList()) + part.tokens }
        .filter { it !is Span.Text || it.text.isNotEmpty() }
    val words = spans.joinToString("") { if (it is Span.Link) words(it.spans) else (it as Span.Text).text }
    if (words.none(Char::isLetterOrDigit) || same(words, title)) return null
    return Block.Paragraph(trimmed(spans))
}

private fun same(a: String, b: String) = a.filter(Char::isLetterOrDigit).equals(b.filter(Char::isLetterOrDigit), ignoreCase = true)

private fun trimmed(spans: List<Span>): List<Span> = spans.mapIndexedNotNull { i, span ->
    if (span !is Span.Text) return@mapIndexedNotNull span
    var text = span.text
    if (i == 0) text = text.trimStart()
    if (i == spans.lastIndex) text = text.trimEnd()
    Span.Text(text).takeIf { text.isNotEmpty() }
}

private fun words(spans: List<Span>): String = spans.joinToString("") { span ->
    when (span) {
        is Span.Text -> span.text
        is Span.Bold -> words(span.spans)
        is Span.Italic -> words(span.spans)
        is Span.Underline -> words(span.spans)
        else -> ""
    }
}

private val BEFORE = Regex("""^\s*(«|‹|<{1,3}|←|⇐)""")
private val AFTER = Regex("""(»|›|>{1,3}|→|⇒)\s*$""")
