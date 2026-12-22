package app.redacted.reader.parser.css

/**
 * Walks through style text for [StyleReader]: comments, strings and escapes are taken whole, so each character is looked
 * at a bounded number of times.
 */
internal class CssScanner(val text: String) {
    /** Where reading stands in [text]. */
    var at = 0

    /** Whether the last text [readUntil] read had a string broken by a line break: its declaration doesn't count. */
    var brokenString = false
        private set

    /**
     * Reads up to the first of [stops] outside brackets and strings, leaving [at] on it; returns the text read (comments
     * out, spaces folded) and the stop found, or null at the end of the text.
     */
    fun readUntil(stops: String): Pair<String, Char?> {
        val out = StringBuilder()
        var depth = 0
        brokenString = false
        while (at < text.length && !(depth == 0 && text[at] in stops)) depth = take(out, depth)
        return out.toString().trim() to text.getOrNull(at)
    }

    /** Takes what starts at [at] (a character, or a whole comment, string or escape) into [out]; returns the new bracket depth. */
    private fun take(out: StringBuilder, depth: Int): Int {
        val c = text[at]
        var next = depth
        when {
            c == '/' && text.getOrNull(at + 1) == '*' -> {
                skipComment()
                out.space()
            }

            c == '"' || c == '\'' -> takeString(out)

            c == '\\' -> {
                out.append(text, at, minOf(at + 2, text.length))
                at += 2
            }

            c.isCssSpace() -> {
                out.space()
                at++
            }

            else -> {
                next += bracketStep(c, depth)
                out.append(c)
                at++
            }
        }
        return next
    }

    private fun takeString(out: StringBuilder) {
        val end = text.stringEnd(at)
        if (text.getOrNull(end) == '\n' && text[end - 1] != text[at]) brokenString = true
        out.append(text, at, end)
        at = end
    }

    private fun StringBuilder.space() {
        if (isNotEmpty() && last() != ' ') append(' ')
    }

    /** Moves past spaces and comments. */
    fun skipSpace() {
        while (at < text.length) {
            when {
                text[at].isCssSpace() -> at++
                text[at] == '/' && text.getOrNull(at + 1) == '*' -> skipComment()
                else -> return
            }
        }
    }

    private fun skipComment() {
        val end = text.indexOf("*/", at + 2)
        at = if (end < 0) text.length else end + 2
    }

    /** Skips the rest of a block whose `{` was just read, past its `}`, without reading what is in it. */
    fun skipBlock() {
        var depth = 1
        while (at < text.length) {
            when (text[at]) {
                '\\' -> at += 2

                '"', '\'' -> at = text.stringEnd(at)

                '/' -> if (text.getOrNull(at + 1) == '*') skipComment() else at++

                '{' -> {
                    depth++
                    at++
                }

                '}' -> {
                    at++
                    if (--depth == 0) return
                }

                else -> at++
            }
        }
        at = minOf(at, text.length)
    }
}

/** +1 for an opening bracket, -1 for a closing one that closes something. */
private fun bracketStep(c: Char, depth: Int) = when {
    c == '(' || c == '[' -> 1
    (c == ')' || c == ']') && depth > 0 -> -1
    else -> 0
}
