package app.redacted.reader.parser.css

/** A selector put into what Jsoup reads, or why it can't be. */
internal sealed interface Translated {
    /** [rest] matches as the page lies untouched; [engaged] as if every touch, focus and check were on. */
    data class Query(val rest: String, val engaged: String) : Translated

    /** CSS a browser knows but Jsoup can't match (`:lang`, `:disabled`): this selector is left out. */
    data object Unreadable : Translated

    /** Not CSS a browser knows (Jsoup's own `:contains`, a typo): the whole rule goes, as in a browser. */
    data object Unknown : Translated
}

/** Matches nothing and everything, inside a compound selector. */
private const val NEVER = ":not(*)"
private const val ALWAYS = ":is(*)"

/** A point of a foldable list, open or not. */
private const val EITHER = ":is(.unfolded, .folded)"

private val INTERACTION = setOf("hover", "focus", "focus-within", "focus-visible", "active", "target", "target-within")
private val STRUCTURE = setOf(
    "root",
    "empty",
    "first-child",
    "last-child",
    "only-child",
    "first-of-type",
    "last-of-type",
    "only-of-type",
)
private val COUNTING = setOf("nth-child", "nth-last-child", "nth-of-type", "nth-last-of-type")
private val LISTS = mapOf("is" to "is", "where" to "is", "-webkit-any" to "is", "not" to "not", "has" to "has")
private val NOT_READ = setOf(
    "lang", "dir", "disabled", "enabled", "default", "indeterminate", "valid", "invalid", "required", "optional",
    "in-range", "out-of-range", "read-only", "read-write", "placeholder-shown", "autofill", "fullscreen", "modal",
    "popover-open", "playing", "paused", "open", "closed", "host", "host-context", "state", "picture-in-picture",
    "user-valid", "user-invalid", "current", "past", "future", "blank",
)

/** Translates the part of a selector Jsoup matches ([Selector.element]), of a rule that [hides] what it finds or not. */
internal fun translate(selector: String, hides: Boolean = false): Translated = Translator(selector, hides, negated = false).run()

private class Translator(private val text: String, private val hides: Boolean, private val negated: Boolean) {
    private val rest = StringBuilder()
    private val engaged = StringBuilder()
    private var outcome: Translated? = null
    private var i = 0

    fun run(): Translated {
        while (i < text.length && outcome == null) step()
        return outcome ?: Translated.Query(rest.toString(), engaged.toString())
    }

    /** An attribute test, `[name op value]`; a test that isn't CSS makes the whole selector unknown. */
    private fun bracket() {
        val end = text.closingEnd(i)
        val test = attribute(text.substring(i + 1, end - 1))
        if (test == null) {
            fail(Translated.Unknown)
        } else {
            both(test)
            i = end
        }
    }

    private fun step() {
        when (text[i]) {
            '\\' -> copy(minOf(i + 2, text.length))
            '"', '\'' -> copy(text.stringEnd(i))
            '[' -> bracket()
            ':' -> pseudoClass()
            '.' -> className()
            else -> copy(i + 1)
        }
    }

    private fun copy(end: Int) {
        both(text.substring(i, end))
        i = end
    }

    private fun both(part: String, engagedPart: String = part) {
        rest.append(part)
        engaged.append(engagedPart)
    }

    private fun fail(why: Translated) {
        if (outcome == null || why == Translated.Unknown) outcome = why
    }

    private fun pseudoClass() {
        if (text.getOrNull(i + 1) == ':') return fail(Translated.Unreadable)
        val nameEnd = text.nameEnd(i + 1)
        val name = text.substring(i + 1, nameEnd).lowercase()
        val end = if (text.getOrNull(nameEnd) == '(') text.closingEnd(nameEnd) else nameEnd
        val inside = if (end > nameEnd) text.substring(nameEnd + 1, end - 1) else null
        i = end
        when {
            inside == null -> bare(name)
            name in COUNTING -> if (" of " in inside.lowercase()) fail(Translated.Unreadable) else both(":$name($inside)")
            name in LISTS -> list(LISTS.getValue(name), inside)
            else -> notRead(name)
        }
    }

    /**
     * A class; Wikidot's script opens and closes a foldable list's point on a touch, trading its class `folded` for
     * `unfolded` and back. So neither class hides anything for good.
     */
    private fun className() {
        val end = text.nameEnd(i + 1)
        when (text.substring(i + 1, end)) {
            "folded" -> both(".folded", if (hides && negated) EITHER else NEVER)
            "unfolded" -> both(".unfolded", if (hides && !negated) NEVER else EITHER)
            else -> both(text.substring(i, end))
        }
        i = end
    }

    /** A pseudo-class without brackets, judged in the page's resting state and when touched. */
    private fun bare(name: String) = when {
        name in INTERACTION -> both(NEVER, ALWAYS)
        name == "visited" -> both(NEVER)
        name == "checked" || name == "selected" -> both("[$name]", ALWAYS)
        name == "link" || name == "any-link" -> both("[href]")
        name == "defined" -> both(ALWAYS)
        name in STRUCTURE -> both(":$name")
        else -> notRead(name)
    }

    private fun notRead(name: String) =
        fail(if (name in NOT_READ || name.startsWith("-webkit-")) Translated.Unreadable else Translated.Unknown)

    /** `:is()`, `:not()` and `:has()`, each selector inside translated too. */
    private fun list(name: String, inside: String) {
        val parts = inside.splitOutside(',').map { Translator(it.trim(), hides, negated != (name == "not")).run() }
        parts.firstOrNull { it !is Translated.Query }?.let { return fail(it) }
        val queries = parts.filterIsInstance<Translated.Query>()
        both(
            queries.joinToString(", ", ":$name(", ")") { it.rest },
            queries.joinToString(", ", ":$name(", ")") { it.engaged },
        )
    }
}

/**
 * An attribute test in what Jsoup reads, or null if it isn't CSS. Jsoup reads `~=` as a regular expression; CSS means a
 * word in a list of words, written here with plain tests.
 */
private fun attribute(text: String): String? {
    val inside = text.trim()
    val nameEnd = inside.nameEnd(0)
    val name = inside.substring(0, nameEnd)
    val rest = inside.substring(nameEnd).trim()
    val operator = OPERATORS.firstOrNull { rest.startsWith(it) }
    val value = operator?.let { attributeValue(rest.substring(it.length)) }
    return when {
        name.isEmpty() || name[0].isDigit() -> null
        rest.isEmpty() -> "[$name]"
        operator == null || value == null -> null
        operator == "~=" -> if (value.isEmpty() || value.any { it.isCssSpace() }) NEVER else wordIn(name, value)
        operator == "|=" -> ":is([$name=${quoted(value)}],[$name^=${quoted("$value-")}])"
        else -> "[$name$operator${quoted(value)}]"
    }
}

private val OPERATORS = listOf("~=", "|=", "^=", "$=", "*=", "=")

private fun wordIn(name: String, word: String) =
    ":is([$name=${quoted(word)}],[$name^=${quoted("$word ")}],[$name$=${quoted(" $word")}],[$name*=${quoted(" $word ")}])"

/** The value after the operator, quotes, escapes and a case flag (` i`, ` s`) taken off; null if it isn't one value. */
private fun attributeValue(text: String): String? {
    val value = text.trim()
    val unquoted = when {
        value.startsWith('"') || value.startsWith('\'') -> {
            val end = value.stringEnd(0)
            value.substring(1, (end - 1).coerceAtLeast(1)).takeIf { value.substring(end).trim().lowercase() in CASE_FLAGS }
        }

        else -> value.split(Regex("\\s+")).let { words ->
            words[0].takeIf {
                words.size == 1 ||
                    words.drop(1).joinToString(" ").lowercase() in CASE_FLAGS
            }
        }
    }
    return unquoted?.let(::unescaped)
}

private val CASE_FLAGS = setOf("", "i", "s")

private fun quoted(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
