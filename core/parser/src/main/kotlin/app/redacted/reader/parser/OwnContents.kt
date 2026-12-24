package app.redacted.reader.parser

import org.jsoup.nodes.Element

/** Whether this is the list of the page's headings that the wiki makes, with nothing of the author's in it: every name leads to its heading. */
internal fun Element.isOwnContents(): Boolean {
    if (id() != "toc") return false
    val names = select("#toc-list a")
    if (names.isEmpty() || names.any { !it.attr("href").startsWith("#toc") }) return false
    val rest = clone().apply { select("#toc-action-bar, .title, #toc-list a").remove() }
    return rest.text().none(Char::isLetterOrDigit)
}
