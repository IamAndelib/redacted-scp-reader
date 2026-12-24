package app.redacted.reader.parser.css

import app.redacted.reader.parser.isHidden
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import java.util.IdentityHashMap

/** On a part the page's CSS takes away with all inside it: how (`display`, `opacity`, …). */
internal const val GONE = "data-css-gone"

/** On a gone part that a touch, a focus or a check box shows on the wiki. */
internal const val REVEALED = "data-css-revealed"

/** On a revealed part that a link on the page shows (`:target`): the id of the mark the link leads to. */
internal const val TARGET = "data-css-target"

/** On a part that shows until such a link is touched, which puts another in its place. */
internal const val LEFT = "data-css-left"

/** On a part placed out of reading order: how (`position`, `order`, …). */
internal const val PLACED = "data-css-placed"

/** On a part whose `::before` or `::after` writes a counter, which the reader can't number. */
internal const val COUNTED = "data-css-counted"

/** On an item of a list that the page shows with no dot or number before it. */
internal const val UNMARKED = "data-css-unmarked"

/** On a box that runs one of the page's own animations. */
internal const val ANIMATED = "data-css-animated"

/** On the content, once its styles are applied. */
private const val APPLIED = "data-css-applied"

/** Tags whose `::before` and `::after` add nothing: no box for them, or no place for words between their parts. */
private val NO_WORDS_INSIDE = setOf(
    "img", "br", "hr", "input", "textarea", "select", "iframe", "video", "audio", "object", "embed", "svg", "canvas",
    "table", "thead", "tbody", "tfoot", "tr", "colgroup", "col", "script", "style",
)

/**
 * A page's style rules, applied to its parts as a phone's browser shows them before anyone touches the page.
 *
 * [apply] writes its answers onto the page itself, so they travel with the parts wherever the parser takes them: [GONE],
 * [REVEALED], [PLACED] and [COUNTED] marks; the words `::before` and `::after` write, put in their places; and text no
 * one can see (see-through, no size, hidden), taken out.
 */
class Styles(pageSheets: List<StyleSheet>) {
    private val sheets = listOf(COMPONENTS) + pageSheets

    /** Applies the styles to [content] and all inside it; selectors are matched on the whole page around it. */
    fun apply(content: Element) {
        if (content.hasAttr(APPLIED)) return
        content.attr(APPLIED, "")
        val root = generateSequence(content) { it.parent() }.last()
        val inContent = IdentityHashMap<Element, Unit>().apply { content.select("*").forEach { put(it, Unit) } }
        val matched = match(sheets, root)
        val looks = Looks(Cascade(matched), sheets.flatMapTo(HashSet()) { it.keyframes })
        val atRest = IdentityHashMap<Element, TextLook>()
        val engaged = IdentityHashMap<Element, TextLook>()
        for (element in root.select("*")) {
            val rest = looks.text(element, element.parent()?.let(atRest::get) ?: TextLook(), engaged = false).also { atRest[element] = it }
            val touched = if (matched.interactive) {
                looks.text(element, element.parent()?.let(engaged::get) ?: TextLook(), engaged = true)
            } else {
                rest
            }
            engaged[element] = touched
            if (element in inContent) {
                mark(element, looks, matched.interactive, rest, touched)
                markLinked(element, matched)
                if (element.normalName() == "li" && looks.unmarked(element)) element.attr(UNMARKED, "")
                if (element.normalName() == "div" && looks.animated(element)) element.attr(ANIMATED, "")
            }
        }
    }

    private fun mark(element: Element, looks: Looks, interactive: Boolean, rest: TextLook, touched: TextLook) {
        looks.gone(element, engaged = false)?.let { way ->
            element.attr(GONE, way)
            if (interactive && looks.gone(element, engaged = true) == null) element.attr(REVEALED, "")
        }
        // A picture is hidden by `visibility` as text is.
        if (rest.invisible && element.normalName() in PICTURES && !element.hasAttr(GONE)) {
            element.attr(GONE, "visibility")
            if (!touched.invisible) element.attr(REVEALED, "")
        }
        looks.placed(element)?.let { element.attr(PLACED, it) }
        // What is gone for good stays gone, whatever a touch does to the words around it.
        if (!element.isHidden()) markText(element, rest, touched)
        if (element.normalName() !in NO_WORDS_INSIDE) {
            write(element, "before", looks, rest)?.let { element.prependChild(TextNode(it)) }
            write(element, "after", looks, rest)?.let { element.appendChild(TextNode(it)) }
        }
    }

    /** What a link on the page does to the part: shows it, or puts another in its place. */
    private fun markLinked(element: Element, matched: Matched) {
        if (element.hasAttr(REVEALED) && element.attr(GONE) == "display") matched.shownBy[element]?.let { element.attr(TARGET, it) }
        if (element in matched.left && !element.hasAttr(GONE)) element.attr(LEFT, "")
    }

    /** Own words no one sees are taken out; words a touch shows make their part one to offer. */
    private fun markText(element: Element, rest: TextLook, touched: TextLook) {
        if (rest.hiddenBy == null) return
        val words = element.textNodes().filter { !it.isBlank }
        when {
            touched.hiddenBy != null -> words.forEach { it.remove() }
            words.isNotEmpty() -> element.attr(REVEALED, "")
        }
    }

    /** The words the element's [pseudo] part writes, if it shows and they hold a letter or digit (not a bare mark). */
    private fun write(element: Element, pseudo: String, looks: Looks, look: TextLook): String? {
        val content = looks.content(element, pseudo) ?: return null
        val words = written(content, element) ?: return null
        if (words.counts) element.attr(COUNTED, "")
        val shown =
            looks.gone(element, engaged = false, pseudo) == null && looks.text(element, look, engaged = false, pseudo).hiddenBy == null
        return words.text.takeIf { shown && it.any(Char::isLetterOrDigit) }
    }

    companion object {
        private val PICTURES = setOf("img", "iframe", "video", "svg", "canvas", "object", "embed")

        /** No rules of the page: only each part's own style counts. */
        val NONE = Styles(emptyList())
    }
}
