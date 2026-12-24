package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Tab
import app.redacted.reader.parser.css.GONE
import app.redacted.reader.parser.css.LEFT
import app.redacted.reader.parser.css.REVEALED
import app.redacted.reader.parser.css.TARGET
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node

/** On a box around parts that a link shows: the link's words. */
private const val LINKED = "data-linked"

/** On the same box: the mark the link leads to. */
internal const val LINKED_ID = "data-linked-id"

/** On a box around such boxes: one page of a small website each. */
private const val SITE = "data-linked-site"

/**
 * Puts the parts of [content] that a link on the page shows (CSS `:target`) where their link is: in a fold under it, or
 * for a menu whose words each swap the page, in tabs. A part that no link leads to stays as it is, to be offered from the
 * original.
 */
internal fun placeLinkedParts(content: Element) {
    val parts = content.select("[$TARGET]").groupBy { it.attr(TARGET) }
    if (parts.isEmpty()) return
    content.waysToOwnStart().forEach(Element::remove)
    if (!placeAsTabs(content, parts)) placeAsFolds(content, parts)
}

/** Lines with nothing but a link to the start of the part they are in ("Back to top"): the app's bar has one. */
internal fun Element.waysToOwnStart(): List<Element> = select("[$TARGET]").flatMap { part ->
    part.linksTo(part.attr(TARGET)).flatMap { link ->
        link.parents().take(1).filter { it.normalName() == "p" && it.holdsOnly(listOf(link)) }
    }
}

/** The fold or tabs that [placeLinkedParts] made of this box; null for any other. */
internal fun WikidotParser.linkedPart(box: Element): List<Block>? = when {
    box.hasAttr(SITE) -> listOf(Block.Tabs(box.children().map { Tab(it.attr(LINKED), blocks(it)) }))
    box.hasAttr(LINKED) -> listOf(Block.Collapsible(box.attr(LINKED), box.attr(LINKED), blocks(box)))
    else -> null
}

private fun placeAsTabs(content: Element, parts: Map<String, List<Element>>): Boolean {
    val front = content.select("[$LEFT]").filter { left -> parts.values.flatten().none { it.isIn(left) || left.isIn(it) } }
    val menu = parts.keys.asSequence().flatMap(content::linksTo).firstNotNullOfOrNull { menuAround(it, parts.keys, content) }
    if (front.isEmpty() || menu == null) return false
    val site = Element("div").attr(SITE, "")
    front.first().before(site)
    menu.select("a").distinctBy { it.leadsTo() }.forEach { link ->
        site.appendChild(linkedBox(link, parts[link.leadsTo()] ?: front))
    }
    menu.remove()
    return true
}

/** The largest box around [link] that holds only links to the parts [ids], two or more, and one back to the front page. */
private fun menuAround(link: Element, ids: Set<String>, content: Element): Element? {
    val menu = link.parents().takeWhile { it != content }.takeWhile { it.holdsOnly(it.select("a")) }.lastOrNull() ?: return null
    val (pages, others) = menu.select("a").map { it.leadsTo() }.distinct().partition { it in ids }
    return menu.takeIf { pages.size > 1 && others == listOf("") }
}

private fun placeAsFolds(content: Element, parts: Map<String, List<Element>>) {
    val lines = LinkedHashMap<List<Node>, MutableList<Element>>()
    for ((id, shown) in parts) {
        val link = content.linksTo(id).firstOrNull { link -> link.linkWords().isNotEmpty() && shown.none(link::isIn) } ?: continue
        val line = link.line()
        // After the folds of the links before it in the same line.
        val before = line.last().following().takeWhile { it is Element && it.hasAttr(LINKED) }
        (before.lastOrNull() ?: line.last()).after(linkedBox(link, shown))
        lines.getOrPut(line) { mutableListOf() }.add(link)
    }
    // A line that says no more than its links is said by their folds.
    lines.filter { (line, links) -> line.holdOnly(links) }.keys.flatten().forEach(Node::remove)
}

/** The paragraph or heading the link is in, else the run of words around it. */
private fun Element.line(): List<Node> {
    val around = parents().first { it.normalName() !in INLINE }
    if (around.normalName() in LINES) return listOf(around)
    val top = (parents() + this).first { it.parent() === around }
    val beside = around.childNodes().toList()
    val inLine = { node: Node -> node !is Element || node.normalName() in INLINE }
    val at = beside.indexOf(top)
    return beside.take(at).takeLastWhile(inLine) + beside.drop(at).takeWhile(inLine)
}

private fun Node.following(): List<Node> = parent()?.childNodes().orEmpty().drop(siblingIndex() + 1)

private fun linkedBox(link: Element, shown: List<Element>) =
    Element("div").attr(LINKED, link.linkWords()).attr(LINKED_ID, link.leadsTo().orEmpty()).apply {
        shown.forEach { part ->
            listOf(GONE, REVEALED, TARGET, LEFT).forEach(part::removeAttr)
            appendChild(part)
        }
    }

private val LINES = setOf("p", "h1", "h2", "h3", "h4", "h5", "h6")
