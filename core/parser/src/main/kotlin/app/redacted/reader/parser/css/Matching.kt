package app.redacted.reader.parser.css

import org.jsoup.nodes.Element
import java.util.IdentityHashMap

/** Most element tests one page's selectors may cost (selectors times elements): past it, the rest isn't matched. */
private const val MOST_CHECKS = 30_000_000L

/** How strongly a declaration applies; the strongest wins. */
internal data class Weight(val tier: Int, val specificity: Specificity, val order: Long, val place: Int = 0) : Comparable<Weight> {
    override fun compareTo(other: Weight) = compareValuesBy(this, other, { it.tier }, { it.specificity }, { it.order }, { it.place })

    companion object {
        /** The browser's own rule for the `hidden` attribute, under every rule of the page. */
        const val BROWSER = 0

        /** The tier of a declaration: own style above rules, `!important` above both; layered rules lose, unless important. */
        fun of(important: Boolean, layered: Boolean, own: Boolean): Int = when {
            own -> if (important) OWN_IMPORTANT else OWN
            important -> if (layered) LAYERED_IMPORTANT else IMPORTANT
            else -> if (layered) LAYERED else PLAIN
        }

        private const val LAYERED = 1
        private const val PLAIN = 2
        private const val OWN = 3
        private const val IMPORTANT = 4
        private const val LAYERED_IMPORTANT = 5
        private const val OWN_IMPORTANT = 6
    }
}

/** One longhand a rule's declaration sets, with the declaration's [place] in the rule. */
private data class Setting(val property: String, val value: String, val important: Boolean, val place: Int)

/** One property set on one element (or its [pseudo] part) by a rule or its own style, at rest, when engaged, or both. */
internal class Applied(
    val property: String,
    val value: String,
    val weight: Weight,
    val pseudo: String?,
    val atRest: Boolean,
    val engaged: Boolean,
)

/** What the page's rules and the elements' own styles set, per element. */
internal class Matched(
    val byElement: IdentityHashMap<Element, MutableList<Applied>>,
    val interactive: Boolean,
    /** Parts that show once a link leads to a mark on the page (`:target`), with the mark's id. */
    val shownBy: IdentityHashMap<Element, String>,
    /** Parts that go once such a link is touched. */
    val left: IdentityHashMap<Element, Unit>,
)

/** Matches every rule that sets an asked property against the page under [root]. */
internal fun match(sheets: List<StyleSheet>, root: Element): Matched {
    val matcher = Matcher(root)
    sheets.forEachIndexed { index, sheet -> sheet.rules.forEach { matcher.rule(it, index.toLong() shl 32) } }
    root.select("*").forEach(matcher::own)
    return Matched(matcher.byElement, matcher.interactive, matcher.shownBy, matcher.left)
}

private class Matcher(private val root: Element) {
    val byElement = IdentityHashMap<Element, MutableList<Applied>>()
    val shownBy = IdentityHashMap<Element, String>()
    val left = IdentityHashMap<Element, Unit>()
    var interactive = false
    private val present = Present(root)
    private val size = root.select("*").size.toLong()
    private var checks = 0L

    fun rule(rule: Rule, sheetOrder: Long) {
        // Each declaration's place in its rule: of two in one rule, the later wins.
        val set = rule.declarations.withIndex().flatMap { (place, d) -> longhands(d).map { (p, v) -> Setting(p, v, d.important, place) } }
        if (set.isEmpty()) return
        val hides = set.any { it.property == "display" && it.value.trim().equals("none", ignoreCase = true) }
        val translated = rule.selectors.map { it to translate(it.element, hides) }
        if (translated.any { it.second == Translated.Unknown }) return
        for ((selector, query) in translated) {
            if (query !is Translated.Query || !present.allows(selector.element) || checks > MOST_CHECKS) continue
            val atRest = select(query.rest)
            val engaged = if (query.engaged == query.rest) atRest else select(query.engaged).also { interactive = true }
            if (TARGETED in selector.element) linked(selector.element, engaged.keys - atRest.keys, set)
            for (element in atRest.keys + engaged.keys) {
                for ((property, value, important, place) in set) {
                    val weight =
                        Weight(Weight.of(important, rule.layered, own = false), selector.specificity, sheetOrder + rule.order, place)
                    add(element, Applied(property, value, weight, selector.pseudo, element in atRest, element in engaged))
                }
            }
        }
    }

    /** Keeps what a rule for a touched link does to [parts]: it shows them or takes them away. */
    private fun linked(selector: String, parts: Set<Element>, set: List<Setting>) {
        val display = set.lastOrNull { it.property == "display" }?.value?.trim()?.lowercase() ?: return
        val mark = TargetMark.find(selector)?.groupValues?.get(1)
        parts.forEach {
            if (display == "none") {
                left[it] = Unit
            } else if (mark != null) {
                shownBy.putIfAbsent(it, mark)
            }
        }
    }

    /** The element's own style, and the browser's rule for `hidden`. */
    fun own(element: Element) {
        val hidden = Weight(Weight.BROWSER, Specificity.NONE, 0)
        if (element.hasAttr("hidden")) add(element, Applied("display", "none", hidden, null, true, true))
        if (!element.hasAttr("style")) return
        // After every rule of the page, and the later of two declarations wins.
        readOwnStyle(element.attr("style")).forEachIndexed { index, declaration ->
            for ((property, value) in longhands(declaration)) {
                if (property == "display" && keepsOwnDisplay(element)) continue
                val tier = Weight.of(declaration.important, layered = false, own = true)
                add(element, Applied(property, value, Weight(tier, Specificity.NONE, OWN_ORDER + index), null, true, true))
            }
        }
    }

    /** The wiki's own folds and tabs open and close by their own style: their fold and tabs read them. */
    private fun keepsOwnDisplay(element: Element) = element.hasClass("collapsible-block-unfolded") || element.id().startsWith("wiki-tab-")

    private fun add(element: Element, applied: Applied) {
        if (applied.property == "display" && keepsOwnDisplay(element) && applied.weight.tier < Weight.of(true, false, false)) return
        byElement.getOrPut(element) { mutableListOf() } += applied
    }

    private fun select(query: String): IdentityHashMap<Element, Unit> {
        checks += size
        val found = IdentityHashMap<Element, Unit>()
        runCatching { root.select(query) }.getOrNull()?.forEach { found[it] = Unit }
        return found
    }
}

/** The tags, classes and ids on the page: a selector naming one that isn't there needs no matching. */
private class Present(root: Element) {
    private val tags = HashSet<String>()
    private val classes = HashSet<String>()
    private val ids = HashSet<String>()

    init {
        root.select("*").forEach { element ->
            tags += element.normalName()
            element.classNames().forEach { classes += it.lowercase() }
            if (element.id().isNotEmpty()) ids += element.id().lowercase()
        }
        // A touch opens a folded point of a foldable list (see [translate]).
        if ("folded" in classes) classes += "unfolded"
    }

    /**
     * False when [selector] can't match here: its last compound names a tag the page lacks, or any compound names a class
     * or id the page lacks (what `:not()` and other brackets name isn't needed).
     */
    fun allows(selector: String): Boolean {
        if ('\\' in selector) return true
        val tag = lastCompound(selector).takeWhile { it.isNameChar() }.lowercase()
        val names = NAMED.findAll(selector.replace(BRACKETED, "")).toList()
        return (tag.isEmpty() || tag in tags) &&
            names.all { (if (it.groupValues[1] == ".") classes else ids).contains(it.groupValues[2].lowercase()) }
    }

    private fun lastCompound(selector: String): String {
        var start = 0
        var i = 0
        while (i < selector.length) {
            val c = selector[i]
            when {
                c == '(' || c == '[' -> i = selector.closingEnd(i)
                c == '"' || c == '\'' -> i = selector.stringEnd(i)
                c.isCssSpace() || c in COMBINATORS -> start = ++i
                else -> i++
            }
        }
        return selector.substring(minOf(start, selector.length))
    }
}

private const val TARGETED = ":target"
private val TargetMark = Regex("""#([A-Za-z0-9_-]+):target(?![A-Za-z0-9_-])""")

private val NAMED = Regex("""([.#])([^.#:\[\]()\s>+~,]+)""")
private val BRACKETED = Regex("""\[[^]]*]|\((?:[^()]|\([^()]*\))*\)""")

/** Where an element's own style stands in the order of rules: after all of the page's. */
private const val OWN_ORDER = Long.MAX_VALUE / 2
