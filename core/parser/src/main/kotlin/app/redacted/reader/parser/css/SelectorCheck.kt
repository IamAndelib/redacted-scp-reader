package app.redacted.reader.parser.css

/** Most compound parts and bracket depth one selector may have, and its longest text: past them it is left out. */
private const val MOST_PARTS = 32
private const val DEEPEST_BRACKETS = 2
private const val LONGEST = 1_024

/** Why a selector text can't be used: broken (the whole rule goes, as in a browser) or past a limit (only it goes). */
internal enum class Unusable { BROKEN, TOO_HEAVY }

/** Checks one selector, already split at commas: [Unusable] if it can't be used, else null. */
internal fun unusable(text: String): Unusable? = when {
    broken(text) -> Unusable.BROKEN
    text.length > LONGEST || parts(text) > MOST_PARTS || bracketDepth(text) > DEEPEST_BRACKETS -> Unusable.TOO_HEAVY
    else -> null
}

private fun broken(text: String) = text.isBlank() || hangs(text) || !text.bracketsClose() || badCharacter(text)

/** Begins or ends with a combinator, which has nothing on one side. */
private fun hangs(text: String) = text.first() in COMBINATORS || text.last() in COMBINATORS

/** The characters that join compound selectors, besides a space. */
internal const val COMBINATORS = ">+~"

/** A brace or semicolon, or a colon with no name after it, outside strings. */
private fun badCharacter(text: String): Boolean {
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (c in ";{}" || (c == ':' && text.getOrNull(i + 1)?.isCssSpace() != false)) return true
        i = when (c) {
            '\\' -> i + 2
            '"', '\'' -> text.stringEnd(i)
            else -> i + 1
        }
    }
    return false
}

private fun bracketDepth(text: String): Int {
    var depth = 0
    var deepest = 0
    for (c in text) {
        if (c == '(' || c == '[') {
            deepest = maxOf(deepest, ++depth)
        } else if (c == ')' || c == ']') {
            depth--
        }
    }
    return deepest
}

/** How many compound parts, between combinators, the selector has outside brackets. */
private fun parts(text: String): Int {
    var count = 1
    var between = false
    var i = 0
    while (i < text.length) {
        val c = text[i]
        when {
            c == '(' || c == '[' -> {
                i = text.closingEnd(i)
                between = false
                continue
            }

            c.isCssSpace() || c in COMBINATORS -> between = true

            between -> {
                count++
                between = false
            }
        }
        i++
    }
    return count
}
