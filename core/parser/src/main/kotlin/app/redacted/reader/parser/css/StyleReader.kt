package app.redacted.reader.parser.css

/** Most style text, rules and block depth one page may have: past them the rest is left out, so no page can stall us. */
private const val LONGEST_TEXT = 512 * 1024
private const val MOST_RULES = 5_000
private const val DEEPEST_BLOCKS = 16

/** Most selectors one nested rule may grow into (each parent times each of its own). */
private const val MOST_NESTED = 64

/**
 * Reads style text in one pass, each character looked at a bounded number of times. It follows the CSS syntax rules
 * where they decide what a page shows: a broken selector loses its rule, a broken declaration only itself, a stray
 * brace spoils the next rule, and an unclosed comment or string ends the text.
 */
internal class StyleReader(text: String) {
    private val scan = CssScanner(if (text.length > LONGEST_TEXT) text.substring(0, LONGEST_TEXT) else text)

    /** Rules in page order; a nested rule's parent keeps the place it had before its block was read. */
    private val slots = mutableListOf<Rule?>()
    private val keyframes = mutableSetOf<String>()
    private var kept = 0
    private var skipped = if (text.length > LONGEST_TEXT) 1 else 0

    /** The whole text as a style sheet: its rules in order, and how many were skipped. */
    fun read(): StyleSheet {
        readRules(layered = false, depth = 0)
        return StyleSheet(slots.filterNotNull(), keyframes, skipped)
    }

    /** Reads the text as one block's declarations, as an element's `style` attribute is read; nothing in it makes a rule. */
    fun readOwnStyle(): List<Declaration> {
        val declarations = mutableListOf<Declaration>()
        do scan.skipSpace() while (blockStep(emptyList(), declarations, layered = false, depth = 1))
        return declarations
    }

    /** Reads rules up to the end of the text, or past the `}` that closes the block they are in. */
    private fun readRules(layered: Boolean, depth: Int) {
        do scan.skipSpace() while (ruleStep(layered, depth))
    }

    /** Reads one rule, at-rule or stray mark of a rule list; false at the list's end. */
    private fun ruleStep(layered: Boolean, depth: Int): Boolean = when {
        scan.at >= scan.text.length -> false

        scan.text[scan.at] == '}' && depth > 0 -> {
            scan.at++
            false
        }

        scan.text[scan.at] == '@' -> {
            atRule(null, layered, depth)
            true
        }

        depth == 0 && scan.text.startsWith("<!--", scan.at) -> {
            scan.at += "<!--".length
            true
        }

        depth == 0 && scan.text.startsWith("-->", scan.at) -> {
            scan.at += "-->".length
            true
        }

        else -> {
            styleRule(layered, depth)
            true
        }
    }

    private fun styleRule(layered: Boolean, depth: Int) {
        // At the top, a stray `}` or `;` joins the selector and spoils it; inside a block, they end it.
        val (prelude, stop) = scan.readUntil(if (depth == 0) "{" else "{};")
        if (stop == '{') {
            scan.at++
            readDeclarations(selectors(prelude, null), layered, depth + 1)
        } else if (stop == ';') {
            scan.at++
        }
    }

    /** Reads a rule's block, past its `}`: declarations, nested rules and nested at-rules. */
    private fun readDeclarations(selectors: List<Selector>, layered: Boolean, depth: Int) {
        if (depth > DEEPEST_BLOCKS) return scan.skipBlock()
        var slot = reserve()
        val declarations = mutableListOf<Declaration>()
        do {
            scan.skipSpace()
            val before = slots.size
            val more = blockStep(selectors, declarations, layered, depth)
            // Declarations after a nested rule come after it in the cascade, as a rule of their own.
            if (slots.size != before) {
                keep(selectors, declarations.toList(), slot, layered)
                declarations.clear()
                slot = reserve()
            }
        } while (more)
        keep(selectors, declarations, slot, layered)
    }

    /** A place in the cascade's order for a rule whose block is still being read. */
    private fun reserve(): Int = slots.size.also { slots += null }

    private fun keep(selectors: List<Selector>, declarations: List<Declaration>, slot: Int, layered: Boolean) {
        if (selectors.isEmpty() || declarations.isEmpty()) return
        if (kept >= MOST_RULES) skipped++ else slots[slot] = Rule(selectors, declarations, slot, layered).also { kept++ }
    }

    /** Reads one item of a rule's block into [declarations]; false at the block's end. */
    private fun blockStep(selectors: List<Selector>, declarations: MutableList<Declaration>, layered: Boolean, depth: Int): Boolean =
        when (scan.text.getOrNull(scan.at)) {
            null -> false

            '}' -> {
                scan.at++
                false
            }

            ';' -> {
                scan.at++
                true
            }

            '@' -> {
                atRule(selectors, layered, depth)
                true
            }

            else -> {
                val (item, stop) = scan.readUntil("{};")
                if (stop == '{') {
                    scan.at++
                    readDeclarations(selectors(item, selectors), layered, depth + 1)
                } else {
                    if (stop == ';') scan.at++
                    if (!scan.brokenString) declarationOf(item)?.let { declarations += it }
                }
                true
            }
        }

    /** An at-rule; [parents] are the selectors of the rule it is nested in, null at the top. */
    private fun atRule(parents: List<Selector>?, layered: Boolean, depth: Int) {
        val nameEnd = scan.text.nameEnd(scan.at + 1)
        val name = scan.text.substring(scan.at + 1, nameEnd).lowercase()
        scan.at = nameEnd
        val (prelude, stop) = scan.readUntil("{};")
        if (stop != '{') {
            if (stop == ';') scan.at++
            return
        }
        scan.at++
        val applies = when {
            name == "media" -> matchesPhone(prelude)

            name == "supports" -> supportedHere(prelude)

            name == "layer" -> true

            name.endsWith("keyframes") -> {
                keyframes += prelude.trim().trim('"', '\'')
                false
            }

            else -> false
        }
        val inLayer = layered || name == "layer"
        when {
            !applies || depth >= DEEPEST_BLOCKS -> scan.skipBlock()
            parents == null -> readRules(inLayer, depth + 1)
            else -> readDeclarations(parents, inLayer, depth + 1)
        }
    }

    /** The selectors of a prelude; none if one of them is broken, as a browser drops the whole rule then. */
    private fun selectors(prelude: String, parents: List<Selector>?): List<Selector> {
        val texts = if (parents == null) prelude.splitOutside(',').map { it.trim() } else nested(parents, prelude)
        if (texts.size > MOST_NESTED) {
            skipped++
            return emptyList()
        }
        val checked = texts.map { it to unusable(it) }
        if (checked.any { it.second == Unusable.BROKEN }) return emptyList()
        skipped += checked.count { it.second == Unusable.TOO_HEAVY }
        return checked.filter { it.second == null }.map { selectorOf(it.first) }
    }
}

/** A declaration from `name: value`, or null when it isn't one (no name, no value). */
private fun declarationOf(item: String): Declaration? {
    val colon = item.indexOf(':')
    if (colon <= 0) return null
    val name = item.substring(0, colon).trim()
    if (name.isEmpty() || name.nameEnd(0) != name.length || name[0].isDigit()) return null
    var value = item.substring(colon + 1).trim()
    val important = value.endsWith("important", ignoreCase = true) &&
        value.dropLast("important".length).trimEnd().endsWith('!')
    if (important) value = value.dropLast("important".length).trimEnd().dropLast(1).trimEnd()
    if (value.isEmpty()) return null
    return Declaration(if (name.startsWith("--")) name else name.lowercase(), value, important)
}

/** Whether an `@supports` block applies: not when it asks for something missing or for another browser's own. */
private fun supportedHere(condition: String): Boolean {
    val lower = condition.trim().lowercase()
    return !lower.startsWith("not") && "-moz-" !in lower && "-ms-" !in lower
}
