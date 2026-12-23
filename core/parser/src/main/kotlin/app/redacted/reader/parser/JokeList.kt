package app.redacted.reader.parser

import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.ListedFile
import app.redacted.reader.model.linkTarget
import org.jsoup.nodes.Element

/** The address of a joke with a number of its own. The others go by all kinds of names. */
private val NumberedJoke = Regex("""scp-(\d{2,5})-j""")

/** The numbered joke files of the wiki's list, by number. */
fun jokeList(html: String): List<ListedFile> =
    readHtml(html).select("#page-content li").mapNotNull(::joke).distinctBy { it.slug }.sortedBy { it.number }

private fun joke(line: Element): ListedFile? {
    // A link to a page that isn't there yet has a class of its own.
    val link = line.selectFirst("> a[href]:not(.newpage)") ?: return null
    val slug = (linkTarget(link.attr("href")) as? LinkTarget.File)?.slug ?: return null
    val number = NumberedJoke.matchEntire(slug)?.run { groupValues[1].toInt() } ?: return null
    return ListedFile(number, line.titleAfter(link), slug = slug)
}
