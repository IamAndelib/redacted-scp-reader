package app.redacted.reader.parser.css

// Small readers of CSS text shared by the style, selector and media readers.

/** The pixels of one `em`, a browser's default font size. */
internal const val EM = 16.0

/** A space in CSS. Non-breaking spaces count: the wiki turns them into spaces when it puts a page's CSS into the page. */
internal fun Char.isCssSpace() = this == ' ' || this == '\t' || this == '\n' || this == '\r' || this == '\u000C' || this == '\u00A0'

/** A letter of a CSS name: letters, digits, `-`, `_` and anything past ASCII. */
internal fun Char.isNameChar() = isLetterOrDigit() || this == '-' || this == '_' || code >= 0x80

/** The index just past the name that starts at [from], escapes included. */
internal fun String.nameEnd(from: Int): Int {
    var i = from
    while (i < length) {
        when {
            this[i] == '\\' -> i += 2
            this[i].isNameChar() && !this[i].isCssSpace() -> i++
            else -> break
        }
    }
    return minOf(i, length)
}

/** The index just past the string whose quote is at [from]. A string also ends at a line break, as in CSS. */
internal fun String.stringEnd(from: Int): Int {
    val quote = this[from]
    var i = from + 1
    while (i < length && this[i] != quote && this[i] != '\n') i += if (this[i] == '\\') 2 else 1
    return when {
        i >= length -> length
        this[i] == quote -> i + 1
        else -> i
    }
}

/** The index just past the bracket that closes the one at [from], strings and escapes skipped. */
internal fun String.closingEnd(from: Int): Int {
    var depth = 0
    var i = from
    while (i < length) {
        when (this[i]) {
            '\\' -> i += 2

            '"', '\'' -> i = stringEnd(i)

            '(', '[' -> {
                depth++
                i++
            }

            ')', ']' -> {
                depth--
                i++
                if (depth == 0) return i
            }

            else -> i++
        }
    }
    return length
}

/** Splits at [separator] where it stands outside brackets and strings. */
internal fun String.splitOutside(separator: Char): List<String> {
    val parts = mutableListOf<String>()
    var start = 0
    var i = 0
    while (i < length) {
        when (this[i]) {
            '\\' -> i += 2

            '"', '\'' -> i = stringEnd(i)

            '(', '[' -> i = closingEnd(i)

            separator -> {
                parts += substring(start, i)
                start = ++i
            }

            else -> i++
        }
    }
    parts += substring(minOf(start, length))
    return parts
}

/** Whether every bracket opened in the text is closed, in order, strings and escapes aside. */
internal fun String.bracketsClose(): Boolean {
    var depth = 0
    var i = 0
    while (i < length && depth >= 0) {
        when (this[i]) {
            '(', '[' -> depth++
            ')', ']' -> depth--
        }
        i = when (this[i]) {
            '\\' -> i + 2
            '"', '\'' -> stringEnd(i)
            else -> i + 1
        }
    }
    return depth == 0
}

/** A CSS string's escapes: `\2014 ` is a code point, `\` before a line break joins lines, `\"` is the character. */
internal fun unescaped(text: String): String {
    val out = StringBuilder()
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (c != '\\' || i + 1 >= text.length) {
            out.append(c)
            i++
            continue
        }
        val hex = text.substring(i + 1).takeWhile { it.isLetterOrDigit() && it.lowercaseChar() in "0123456789abcdef" }.take(6)
        when {
            hex.isNotEmpty() -> {
                hex.toInt(16).takeIf { it in 1..0x10FFFF && it !in 0xD800..0xDFFF }?.let { out.appendCodePoint(it) } ?: out.append('\uFFFD')
                i += 1 + hex.length
                if (text.getOrNull(i)?.isCssSpace() == true) i++
            }

            text[i + 1] == '\n' -> i += 2

            else -> {
                out.append(text[i + 1])
                i += 2
            }
        }
    }
    return out.toString()
}
