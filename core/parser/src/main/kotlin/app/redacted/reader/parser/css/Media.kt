package app.redacted.reader.parser.css

/** The phone the app reads for, in CSS pixels: what `@media` queries are matched against. */
private const val WIDTH = 400.0
private const val HEIGHT = 800.0
private const val DOTS_PER_PIXEL = 2.75
private const val EM = 16.0

/**
 * Whether a media query list matches the phone. A query that names something unknown doesn't match, also under
 * `not`, as in a browser.
 */
fun matchesPhone(query: String): Boolean {
    val list = query.lowercase().replace('\u00A0', ' ').trim()
    if (list.isEmpty()) return true
    return list.splitOutside(',').any { MediaQuery(it.trim()).matches() }
}

/** One query of a list, read by recursive descent; true, false, or null when unknown. */
private class MediaQuery(private val text: String) {
    private var at = 0

    fun matches(): Boolean = (query() == true) && done()

    private fun query(): Boolean? {
        if (peek() == '(' || (word("not ") && peekAfterSpace('('))) return condition(allowOr = true)
        val negated = when {
            take("not") -> true
            take("only") -> false
            else -> false
        }
        val type = when (val name = name()) {
            "all", "screen" -> true
            "print", "speech", "tv", "projection", "handheld", "aural", "braille", "embossed", "tty" -> false
            else -> null
        }
        val rest = if (take("and")) condition(allowOr = false) else true
        val both = and(type, rest)
        return if (negated) both?.not() else both
    }

    /** `(a) and (b)`, `(a) or (b)`, `not (a)`. */
    private fun condition(allowOr: Boolean): Boolean? {
        if (take("not")) return inParens()?.not()
        var result = inParens()
        if (take("and")) {
            do result = and(result, inParens()) while (take("and"))
        } else if (allowOr && take("or")) {
            do result = or(result, inParens()) while (take("or"))
        }
        return result
    }

    private fun inParens(): Boolean? {
        val end = if (peek() == '(') text.closingEnd(at) else -1
        if (end < 0 || !text.substring(at, end).bracketsClose() || text[end - 1] != ')') {
            at = text.length + 1
            return null
        }
        val inside = text.substring(at + 1, end - 1).trim()
        at = end
        return if (inside.startsWith('(') || inside.startsWith("not ")) {
            MediaQuery(inside).let { it.condition(allowOr = true).takeIf { _ -> it.done() } }
        } else {
            feature(inside)
        }
    }

    fun done(): Boolean {
        space()
        return at == text.length
    }

    private fun space() {
        while (at < text.length && text[at].isCssSpace()) at++
    }

    private fun peek(): Char? {
        space()
        return text.getOrNull(at)
    }

    private fun peekAfterSpace(c: Char) = text.substring(at).removePrefix("not").trimStart().startsWith(c)

    private fun word(prefix: String): Boolean {
        space()
        return text.startsWith(prefix, at)
    }

    /** Takes a keyword if it stands whole at the reading place. */
    private fun take(keyword: String): Boolean {
        space()
        if (!text.startsWith(keyword, at) || text.getOrNull(at + keyword.length)?.isNameChar() == true) return false
        at += keyword.length
        return true
    }

    private fun name(): String {
        space()
        val end = text.nameEnd(at)
        return text.substring(at, end).also { at = end }
    }
}

private fun and(a: Boolean?, b: Boolean?) = if (a == false || b == false) {
    false
} else if (a == null || b == null) {
    null
} else {
    true
}

private fun or(a: Boolean?, b: Boolean?) = if (a == true || b == true) {
    true
} else if (a == null || b == null) {
    null
} else {
    false
}

/** One feature: `(name)`, `(name: value)` or a range with `<`, `>` and `=`. */
private fun feature(text: String): Boolean? {
    if (':' in text) {
        val (name, value) = text.split(':', limit = 2).map { it.trim() }
        return when {
            name.startsWith("min-") -> compare(name.removePrefix("min-"), value) { it >= 0 }
            name.startsWith("max-") -> compare(name.removePrefix("max-"), value) { it <= 0 }
            name.startsWith("-webkit-min-") -> compare(name.removePrefix("-webkit-min-"), value) { it >= 0 }
            name.startsWith("-webkit-max-") -> compare(name.removePrefix("-webkit-max-"), value) { it <= 0 }
            else -> discrete(name, value) ?: compare(name, value) { it == 0 }
        }
    }
    if (text.any { it in "<>=" }) return range(text)
    return when (text) {
        "width", "height", "device-width", "device-height", "aspect-ratio", "orientation", "color", "pointer",
        "any-pointer", "resolution", "scripting", "update", "prefers-reduced-motion", "prefers-color-scheme",
        -> discrete(text, null) ?: true

        "hover", "any-hover", "monochrome", "grid", "forced-colors", "inverted-colors", "prefers-contrast" -> false

        else -> null
    }
}

/** Features with a word for a value; null when [name] is not one of them. */
private fun discrete(name: String, value: String?): Boolean? {
    val phone = mapOf(
        "orientation" to "portrait",
        "hover" to "none",
        "any-hover" to "none",
        "pointer" to "coarse",
        "any-pointer" to "coarse",
        "prefers-color-scheme" to "light",
        "prefers-reduced-motion" to "no-preference",
        "prefers-contrast" to "no-preference",
        "forced-colors" to "none",
        "inverted-colors" to "none",
        "scripting" to "enabled",
        "update" to "fast",
        "display-mode" to "browser",
        "color-gamut" to "srgb",
        "dynamic-range" to "standard",
    )
    val has = phone[name] ?: return null
    return value == null || value == has
}

/** The phone's value of a feature with a size, a ratio or a number; null when it has none. */
private fun phoneValue(name: String): Double? = when (name) {
    "width", "device-width" -> WIDTH
    "height", "device-height" -> HEIGHT
    "aspect-ratio", "device-aspect-ratio" -> WIDTH / HEIGHT
    "resolution" -> DOTS_PER_PIXEL
    "device-pixel-ratio" -> DOTS_PER_PIXEL
    "color" -> 8.0
    "monochrome", "grid" -> 0.0
    else -> null
}

private fun compare(name: String, value: String, test: (Int) -> Boolean): Boolean? {
    val phone = phoneValue(name) ?: return null
    val given = number(name, value) ?: return null
    return test(phone.compareTo(given))
}

/** Reads a value in the feature's own unit: px, em and rem for sizes, dppx, x and dpi for resolution, a/b for ratios. */
private fun number(name: String, value: String): Double? {
    val v = value.trim()
    if (name.endsWith("aspect-ratio")) return ratio(v)
    val unit = v.dropWhile { it.isDigit() || it in ".-+" }
    val amount = v.dropLast(unit.length).toDoubleOrNull()
    val scale = when (name) {
        "resolution" -> RESOLUTION_UNITS[unit]
        "device-pixel-ratio", "color", "monochrome", "grid" -> if (unit.isEmpty()) 1.0 else null
        else -> if (unit.isEmpty() && amount == 0.0) 1.0 else LENGTH_UNITS[unit]
    }
    return if (amount != null && scale != null) amount * scale else null
}

private val LENGTH_UNITS = mapOf(
    "px" to 1.0,
    "em" to EM,
    "rem" to EM,
    "pt" to 4.0 / 3,
    "pc" to 16.0,
    "in" to 96.0,
    "cm" to 96 / 2.54,
    "mm" to 96 / 25.4,
)
private val RESOLUTION_UNITS = mapOf("dppx" to 1.0, "x" to 1.0, "dpi" to 1 / 96.0, "dpcm" to 2.54 / 96)

/** A ratio such as `16/9`, or one number. */
private fun ratio(value: String): Double? {
    val parts = value.split('/').map { it.trim().toDoubleOrNull() }
    val a = parts.first()
    val b = if (parts.size > 1) parts[1] else 1.0
    return if (a != null && b != null && b != 0.0) a / b else null
}

/** `(width <= 600px)`, `(400px < width)`, `(300px < width < 500px)`. */
private fun range(text: String): Boolean? {
    val pieces = RANGE_SIGN.split(text).map { it.trim() }
    val signs = RANGE_SIGN.findAll(text).map { it.value.trim() }.toList()
    val nameAt = pieces.indexOfFirst { phoneValue(it) != null }
    val name = pieces.getOrElse(nameAt) { "" }
    val values = pieces.mapIndexedNotNull { i, piece -> if (i == nameAt) phoneValue(piece) else number(name, piece) }
    if (nameAt < 0 || pieces.size !in 2..3 || values.size != pieces.size) return null
    return signs.indices.all { holds(values[it], signs[it], values[it + 1]) }
}

private val RANGE_SIGN = Regex("""\s*(<=|>=|<|>|=)\s*""")

private fun holds(left: Double, sign: String, right: Double) = when (sign) {
    "<" -> left < right
    "<=" -> left <= right
    ">" -> left > right
    ">=" -> left >= right
    else -> left == right
}
