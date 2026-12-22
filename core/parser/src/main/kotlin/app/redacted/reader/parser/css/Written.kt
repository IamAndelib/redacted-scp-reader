package app.redacted.reader.parser.css

import org.jsoup.nodes.Element

/** What a `content` value writes: its text, and whether it counts (a counter the reader can't number). */
internal data class Written(val text: String, val counts: Boolean)

/**
 * Reads a `content` value of `::before` or `::after` on [element]: strings joined, `attr()` looked up, quotes as marks.
 * Pictures and what comes after `/` (words for screen readers) write nothing here.
 */
internal fun written(content: String, element: Element): Written? {
    val value = content.trim()
    if (value.lowercase() in setOf("none", "normal", "", "initial", "unset", "inherit", "revert")) return null
    val out = StringBuilder()
    var counts = false
    var i = 0
    while (i < value.length && value[i] != '/') {
        val c = value[i]
        val nameEnd = value.nameEnd(i)
        val name = value.substring(i, nameEnd).lowercase()
        val end = if (value.getOrNull(nameEnd) == '(') value.closingEnd(nameEnd) else nameEnd
        when {
            c == '"' || c == '\'' -> value.stringEnd(i).let { out.append(unescaped(value.substring(i + 1, it).removeSuffix(c.toString()))) }

            name == "attr" -> out.append(
                element.attr(value.substring(nameEnd + 1, (end - 1).coerceAtLeast(nameEnd + 1)).trim().substringBefore(' ')),
            )

            name == "counter" || name == "counters" -> counts = true

            name == "open-quote" -> out.append('\u201C')

            name == "close-quote" -> out.append('\u201D')
        }
        i = when {
            c == '"' || c == '\'' -> value.stringEnd(i)
            end > i -> end
            else -> i + 1
        }
    }
    return Written(out.toString(), counts)
}
