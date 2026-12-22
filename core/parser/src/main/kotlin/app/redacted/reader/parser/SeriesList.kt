package app.redacted.reader.parser

import app.redacted.reader.model.ListedFile
import app.redacted.reader.model.numbersIn
import org.jsoup.nodes.Element

private val Address = Regex("""(?:https?://[^/]+)?/([a-z0-9-]+)""")
private val Numbered = Regex("""scp-(\d{3,4})""", RegexOption.IGNORE_CASE)

/** Between a number and its title: mostly a dash, sometimes a comma or nothing. */
private val Between = Regex("""^[\s\u00A0,:/–—-]+""")

/** What a link says that names only the number. */
private val OnlyNumber = Regex("""(?:SCP[- ])?[\dX]+""", RegexOption.IGNORE_CASE)

/** Stands in for a line's link while the words after it are read. */
private const val MARK = "\uE000"

/**
 * The files on the wiki's list of a series, in the order of their numbers. The address gives the number, as many files
 * hide theirs in the list as part of the story. Where it has none, the link's own words do.
 */
fun seriesList(html: String, series: Int): List<ListedFile> {
    val numbers = numbersIn(series)
    return readHtml(html).select("#page-content li").mapNotNull { line -> listedFile(line, numbers) }
        .distinctBy { it.number }.sortedBy { it.number }
}

private fun listedFile(line: Element, numbers: IntRange): ListedFile? {
    // The last one, as some lines strike the number out and link it again.
    val link = line.select("a[href]").lastOrNull { numberOf(it) in numbers } ?: return null
    val number = numberOf(link) ?: return null
    val slug = slugOf(link) ?: return null
    if (link.hasClass("newpage")) return ListedFile(number, "", written = false, slug)
    val named = link.text()
    line.select("[style*=font-size:0]").remove()
    link.text(MARK)
    val title = line.text().substringAfter(MARK).replace(Between, "").trim()
    return ListedFile(number, title.ifEmpty { named.takeUnless(OnlyNumber::matches).orEmpty() }, slug = slug)
}

private fun slugOf(link: Element): String? = Address.matchEntire(link.attr("href"))?.groupValues?.get(1)

private fun numberOf(link: Element): Int? = slugOf(link)?.let { Numbered.matchEntire(it) ?: Numbered.matchEntire(link.text()) }
    ?.groupValues?.get(1)?.toInt()
