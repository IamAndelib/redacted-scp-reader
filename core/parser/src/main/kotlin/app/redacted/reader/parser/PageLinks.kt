package app.redacted.reader.parser

import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/** The links to the mark [id], without those the page hides. */
internal fun Element.linksTo(id: String) = select("a[href^=#]").filter { it.leadsTo() == id && !it.isHidden() }

/** The mark on this page the link leads to: empty for the page itself, and null for a link to somewhere else. */
internal fun Element.leadsTo(): String? = attr("href").takeIf { it.startsWith("#") }?.trimStart('#')

internal fun Element.isIn(other: Element) = this === other || parents().any { it === other }

/** The link's words, without the marks for the writing direction some links end in. */
internal fun Element.linkWords() = text().trim { it.isWhitespace() || it.category == CharCategory.FORMAT }

/** Whether the part holds no other words than those of [links], and no picture. */
internal fun Element.holdsOnly(links: List<Element>) = links.isNotEmpty() && select("img").isEmpty() && letters(text()) == links.letters()

internal fun List<Element>.letters() = letters(joinToString("") { it.text() })

internal fun letters(text: String) = text.filter(Char::isLetterOrDigit)

internal fun Node.textOf() = if (this is Element) text() else (this as? TextNode)?.text().orEmpty()
