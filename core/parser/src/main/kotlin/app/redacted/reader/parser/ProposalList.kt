package app.redacted.reader.parser

import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.Proposal
import app.redacted.reader.model.SERIES
import app.redacted.reader.model.linkTarget
import org.jsoup.nodes.Element

private val SeriesHeading = Regex("""Series (\d+)""", RegexOption.IGNORE_CASE)
private val CodeName = Regex("""^CODE NAME:\s*""", RegexOption.IGNORE_CASE)

/** Between a link and the title after it. */
private val Dash = Regex("""^[\s\u00A0–—-]+""")

/** What a line of a list says after its [link]. */
internal fun Element.titleAfter(link: Element): String {
    link.remove()
    return text().replace(Dash, "").trim()
}

/**
 * The files the wiki has for 001, in its order. Its page has them twice: at random, drawn by a script, and by series,
 * each series under a heading of its own. Only those are read.
 */
fun proposalList(html: String): List<Proposal> {
    val lists = readHtml(html).select("#page-content div.divider").mapNotNull { it.parent() }.distinct()
    return lists.flatMap(::proposalsIn).distinctBy { it.slug }
}

private fun proposalsIn(list: Element): List<Proposal> {
    var series: Int? = null
    return list.children().mapNotNull { line ->
        if (line.hasClass("divider")) {
            series =
                SeriesHeading.matchEntire(line.text().trim())?.run {
                    groupValues[1].toIntOrNull()?.minus(1)
                }?.takeIf { it in 0 until SERIES }
            null
        } else {
            series?.let { proposal(line, it) }
        }
    }
}

private fun proposal(line: Element, series: Int): Proposal? {
    val link = line.select("a[href]").firstOrNull { CodeName.containsMatchIn(it.text()) } ?: return null
    val target = linkTarget(link.attr("href")) as? LinkTarget.File ?: return null
    val codeName = link.text().replace(CodeName, "").trim()
    return Proposal(target.slug, line.titleAfter(link).ifEmpty { codeName }, codeName, series)
}
