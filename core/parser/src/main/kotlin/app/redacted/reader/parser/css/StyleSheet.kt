package app.redacted.reader.parser.css

/** A page's style rules, in the order the page gives them, with only the ones a phone applies. */
class StyleSheet(
    val rules: List<Rule>,
    /** Names of the page's animations: an element running one may start hidden and then show. */
    val keyframes: Set<String>,
    /** Rules and selectors left out because the page went past a limit, and 1 more if its text was cut. */
    val skipped: Int,
)

/** One style rule: what it applies to and what it sets. [order] grows down the page. */
class Rule(
    val selectors: List<Selector>,
    val declarations: List<Declaration>,
    val order: Int,
    /** Inside an `@layer` block: weaker than rules outside any layer. */
    val layered: Boolean,
)

/**
 * One selector of a rule, split at its commas. [element] is what Jsoup matches; [pseudo] names the `::before` or
 * other part of the element it styles, if any.
 */
class Selector(val text: String, val element: String, val pseudo: String?, val specificity: Specificity)

/** A property and its value, `!important` taken off. */
class Declaration(val property: String, val value: String, val important: Boolean)

/** How specific a selector is: ids, then classes (with attributes and pseudo-classes), then types. */
data class Specificity(val ids: Int, val classes: Int, val types: Int) : Comparable<Specificity> {
    override fun compareTo(other: Specificity) = compareValuesBy(this, other, { it.ids }, { it.classes }, { it.types })

    operator fun plus(other: Specificity) = Specificity(ids + other.ids, classes + other.classes, types + other.types)

    companion object {
        val NONE = Specificity(0, 0, 0)
    }
}

/** Reads a page's style text as a browser does, as far as the parser needs it. Never fails; bad parts are skipped. */
fun readStyles(text: String): StyleSheet = StyleReader(text).read()

/** The declarations of an element's own `style` attribute. */
internal fun readOwnStyle(text: String): List<Declaration> = StyleReader(text).readOwnStyle()
