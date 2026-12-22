package app.redacted.reader.parser.css

private val OLD_PSEUDO_ELEMENTS = setOf("before", "after", "first-line", "first-letter")
private val TAKE_HEAVIEST = setOf("is", "not", "has", "matches", "-webkit-any", "-moz-any")

/** Builds a [Selector] from a usable text: the part a pseudo-element names is taken off what Jsoup will match. */
internal fun selectorOf(text: String): Selector {
    val (element, pseudo) = splitPseudo(text)
    return Selector(text, element, pseudo, specificityOf(text))
}

private fun splitPseudo(text: String): Pair<String, String?> {
    var i = 0
    var found = -1
    var nameEnd = -1
    while (i < text.length) {
        when (text[i]) {
            '\\' -> i += 2

            '"', '\'' -> i = text.stringEnd(i)

            '(', '[' -> i = text.closingEnd(i)

            ':' -> {
                val double = text.getOrNull(i + 1) == ':'
                val start = if (double) i + 2 else i + 1
                val end = text.nameEnd(start)
                if (double || text.substring(start, end).lowercase() in OLD_PSEUDO_ELEMENTS) {
                    found = i
                    nameEnd = end
                }
                i = end.coerceAtLeast(i + 1)
            }

            else -> i++
        }
    }
    if (found < 0) return text to null
    val pseudo = text.substring(if (text[found + 1] == ':') found + 2 else found + 1, nameEnd).lowercase()
    val afterName = if (text.getOrNull(nameEnd) == '(') text.closingEnd(nameEnd) else nameEnd
    val before = text.substring(0, found).trimEnd()
    val element = when {
        before.isEmpty() -> "*"
        text[found - 1].isCssSpace() || before.last() in COMBINATORS -> "$before *"
        else -> before
    }
    return element + text.substring(afterName) to pseudo
}

/** The selector's specificity, counted as CSS Selectors 4 counts it. */
internal fun specificityOf(text: String): Specificity {
    var sum = Specificity.NONE
    var i = 0
    while (i < text.length) {
        val c = text[i]
        when {
            c == '#' -> {
                sum += Specificity(1, 0, 0)
                i = text.nameEnd(i + 1)
            }

            c == '.' -> {
                sum += Specificity(0, 1, 0)
                i = text.nameEnd(i + 1)
            }

            c == '[' -> {
                sum += Specificity(0, 1, 0)
                i = text.closingEnd(i)
            }

            c == ':' -> i = pseudoWeight(text, i).let { (weight, end) ->
                sum += weight
                end
            }

            c == '\\' || c == '_' || c.isLetter() || c.code >= 0x80 || (c == '-' && text.nameEnd(i) > i + 1) -> {
                sum += Specificity(0, 0, 1)
                i = text.nameEnd(i)
            }

            else -> i++
        }
    }
    return sum
}

/** The weight of the pseudo-class or pseudo-element at [colon], and where it ends. */
private fun pseudoWeight(text: String, colon: Int): Pair<Specificity, Int> {
    val double = text.getOrNull(colon + 1) == ':'
    val start = if (double) colon + 2 else colon + 1
    val nameEnd = text.nameEnd(start)
    val name = text.substring(start, nameEnd).lowercase()
    val hasArguments = text.getOrNull(nameEnd) == '('
    val end = if (hasArguments) text.closingEnd(nameEnd) else nameEnd
    if (double || name in OLD_PSEUDO_ELEMENTS) return Specificity(0, 0, 1) to end
    if (!hasArguments) return Specificity(0, 1, 0) to end
    val inside = text.substring(nameEnd + 1, (end - 1).coerceAtLeast(nameEnd + 1))
    val weight = when (name) {
        "where" -> Specificity.NONE
        in TAKE_HEAVIEST -> heaviest(inside)
        "nth-child", "nth-last-child" -> Specificity(0, 1, 0) + ofPart(inside)
        else -> Specificity(0, 1, 0)
    }
    return weight to end
}

private fun heaviest(list: String) = list.splitOutside(',').maxOfOrNull { specificityOf(it.trim()) } ?: Specificity.NONE

/** The selector list after `of` in `:nth-child(2n of .x)`, weighed as its heaviest. */
private fun ofPart(inside: String): Specificity {
    val of = Regex("""\sof\s""", RegexOption.IGNORE_CASE).find(inside) ?: return Specificity.NONE
    return heaviest(inside.substring(of.range.last + 1))
}

/** The selectors of a rule nested in rules with [parents]: `&` stands for each parent, else the child is inside it. */
internal fun nested(parents: List<Selector>, child: String): List<String> = parents.filter { it.pseudo == null }.flatMap { parent ->
    child.splitOutside(',').map { part ->
        val trimmed = part.trim()
        when {
            '&' !in trimmed -> "${parent.text} $trimmed"

            // At the start, `&:hover` and `& .b` read the same as the parent written out.
            trimmed.startsWith('&') -> "${parent.text}${trimmed.drop(1).replace("&", ":is(${parent.text})")}"

            // Further on, the parent stays whole: `.c &` is not `.c .a .b`, and `p&` is not `pdiv`.
            else -> trimmed.replace("&", ":is(${parent.text})")
        }
    }
}
