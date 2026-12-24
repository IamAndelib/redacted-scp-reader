package app.redacted.reader.parser

import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/** The links to the mark [id], without those the page hides. */
internal fun Element.linksTo(id: String) = select("a[href^=#]").filter { link ->
    link.leadsTo() == id && !link.isHidden() &&
        link.parents().none { it.isHidden() }
}

/** The mark on this page the link leads to: empty for the page itself, and null for a link to somewhere else. */
internal fun Element.leadsTo(): String? = attr("href").takeIf { it.startsWith("#") }?.trimStart('#')

internal fun Element.isIn(other: Element) = this === other || parents().any { it === other }

/** The link's words, without the marks for the writing direction some links end in. */
internal fun Element.linkWords() = text().trim { it.isWhitespace() || it.category == CharCategory.FORMAT }

internal fun Element.holdsOnly(links: List<Element>) = listOf(this).holdOnly(links)

/** Whether these parts hold no words but those of [links], and nothing else to see or to touch. */
internal fun List<Node>.holdOnly(links: List<Element>): Boolean {
    val others = filterIsInstance<Element>().flatMap { it.select(SHOWN) }.filterNot { it in links }
    return links.isNotEmpty() && others.isEmpty() && letters { it.textOf() } == links.letters { it.text() }
}

private fun <T : Node> List<T>.letters(textOf: (T) -> String) = joinToString("", transform = textOf).filter(Char::isLetterOrDigit)

private fun Node.textOf() = if (this is Element) text() else (this as? TextNode)?.text().orEmpty()
