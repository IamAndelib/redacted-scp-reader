package app.redacted.reader.parser

import app.redacted.reader.model.Span
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/** On words that links on the page lead to: the names of their marks. */
internal const val LINKED_WORDS = "data-marks"

/** On a link to words that aren't on the page. */
internal const val NOWHERE = "data-leads-nowhere"

/** Words that name a fold or a tab: they become its label, and the marks before them belong to what is inside. */
private const val LABELS = ".collapsible-block-folded, .collapsible-block-unfolded-link, .yui-nav, #toc"

/**
 * Marks the words that links of this page lead to, "see Addendum 2" and the like: those at the link's mark, or the first ones
 * after it. A link that leads to no words becomes one that leads nowhere, as it does on the wiki.
 */
internal fun Element.markLinkedWords() {
    val links = select("a[href^=#]").filter { !it.leadsTo().isNullOrEmpty() && it.parents().none { around -> around.`is`(LABELS) } }
    if (links.isEmpty()) return
    val wanted = links.mapNotNull { it.leadsTo() }.toSet()
    val found = mutableMapOf<TextNode, List<String>>()
    var waiting = emptyList<String>()
    val shownBy = select("[$LINKED_ID]").map { it.attr(LINKED_ID) }.toSet()
    traverse { node, _ ->
        if (node is Element) {
            waiting = waiting + node.markNames(shownBy).filter { it in wanted && it !in waiting }
        } else if (node is TextNode && waiting.isNotEmpty() && node.holdsWordsShown()) {
            found[node] = waiting
            waiting = emptyList()
        }
    }
    found.forEach { (words, marks) ->
        val marked = Element("span").attr(LINKED_WORDS, marks.joinToString(" "))
        words.replaceWith(marked)
        marked.appendChild(words)
    }
    val reached = found.values.flatten().toSet()
    links.filter { it.leadsTo() !in reached }.forEach { it.attr(NOWHERE, "") }
}

/** The names links know this part by. A mark whose text was put behind a link, [shownBy] it, stands where that text is now. */
private fun Element.markNames(shownBy: Set<String>): List<String> {
    if (hasAttr(LINKED_ID)) return listOf(attr(LINKED_ID))
    // The wiki writes "u-" before the names authors give.
    val names = listOf(id(), id().removePrefix("u-"), if (normalName() == "a") attr("name") else "")
    return names.filter { it.isNotEmpty() && it !in shownBy }.distinct()
}

private fun Node.holdsWordsShown() = this is TextNode && text().any(Char::isLetterOrDigit) &&
    generateSequence(parent() as? Element) { it.parent() }.none { it.isHidden() || it.`is`(LABELS) }

/** [spans] with the marks this part carries on its first words. */
internal fun Element.withMarks(spans: List<Span>): List<Span> {
    val words = spans.firstOrNull() as? Span.Text ?: return spans
    return listOf(words.copy(marks = attr(LINKED_WORDS).split(' '))) + spans.drop(1)
}
