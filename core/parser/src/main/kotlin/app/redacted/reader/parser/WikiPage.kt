package app.redacted.reader.parser

import app.redacted.reader.model.Article
import app.redacted.reader.model.ArticleFlag
import app.redacted.reader.model.ArticleType
import app.redacted.reader.model.ClassLabel
import app.redacted.reader.model.Credit
import app.redacted.reader.model.CreditRole
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.pictures
import app.redacted.reader.model.sourceUrl
import app.redacted.reader.parser.css.Styles
import app.redacted.reader.parser.css.readStyles
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.time.Instant

/** Turns a whole page of the wiki, as a browser gets it, into an [Article]. */
class WikiPage {
    /** Null when [html] isn't a complete page. The line with the revision is near the end of every page. */
    fun article(html: String, slug: String): Article? = read(html, slug)?.article

    /** The same, with what a file in parts needs. [notesBefore] is how many footnotes the parts before this page have. */
    internal fun read(html: String, slug: String, notesBefore: Int = 0): PageReading? {
        val page = readHtml(html)
        val content = page.selectFirst("#page-content") ?: return null
        val information = page.selectFirst("#page-info") ?: return null
        val tags = page.select(".page-tags a").map { it.text() }.filterNot { it.startsWith("_") }
        val citation = citation(content)
        val pictureCredits = pictureCredits(content)
        // Before the parser reads the page, which moves parts of it.
        val warnings = contentWarnings(content)
        val title = page.selectFirst("#page-title")?.text().orEmpty().ifEmpty { slug }
        val led = neighbours(WikidotParser(pictureCredits, stylesOf(page), notesBefore).parse(content), title)
        val acs =
            content.selectFirst(".anom-bar-container")?.let(::classBar) ?: content.selectFirst("div.scale, table.scale")?.let(::olderHeader)
        val article = Article(
            slug = slug,
            title = title,
            sourceUrl = sourceUrl(slug),
            type = type(tags),
            displayNumber = NUMBERED.matchEntire(slug)?.groupValues?.get(1)?.uppercase(),
            classes = tags.mapNotNull(CLASSES::get).map { ClassLabel(it) }.ifEmpty { listOfNotNull(acs?.label) },
            acs = acs,
            flags = if (pictures(led.blocks).any { it.obscured }) warnings.flags + ArticleFlag.OBSCURES else warnings.flags,
            tags = tags,
            rating = rating(page),
            credits = credits(content, citation),
            pictureCredits = pictureCredits,
            contentWarnings = warnings.kinds,
            license = citation?.let(::license) ?: WIKI_LICENSE,
            updatedAt = information.selectFirst(".odate")?.let(::time),
            blocks = led.blocks,
            previous = led.previous,
            next = led.next,
        )
        return PageReading(article, partsLinked(content, slug), maxOf(notesBefore, content.highestFootnote()))
    }

    private fun type(tags: List<String>) = TYPES.entries.find { it.key in tags }?.value ?: ArticleType.OTHER

    /** Who the page itself names, in [content]. Empty for many old pages, and for some that leave it out on purpose. */
    internal fun credits(content: Element, citation: Element? = citation(content)): List<Credit> =
        citation?.let(::cited).orEmpty().ifEmpty { boxNames(content) }

    /** The box can name pictures too, each with a license of its own. */
    private fun citation(content: Element): Element? =
        content.select(".licensebox blockquote p").find { BY.containsMatchIn(it.beginning()) }

    /** The box cites the page as `"SCP-000" by A and B, rewritten by C, from the SCP Wiki`. */
    private fun cited(citation: Element): List<Credit> {
        val by = BY.find(citation.beginning())?.groupValues?.get(1) ?: return emptyList()
        val authors = by.split(ROLE).first()
        val later = ROLE.findAll(by).map { it.groupValues[1] }.zip(by.split(ROLE).drop(1).asSequence())
        return names(authors).map { Credit(it) } + later.flatMap { (did, who) ->
            names(who).map { Credit(it, if (did == "translated") CreditRole.TRANSLATOR else CreditRole.REWRITE) }
        }
    }

    /** A citation is short. The limit keeps made-up ones from taking minutes to search. */
    private fun Element.beginning() = text().take(5_000)

    /** The names in the boxes about the file: the author box, and the first part of the credit window. */
    private fun boxNames(content: Element): List<Credit> =
        content.select(".authorlink-wrapper .authorbox .printuser, #u-credit-view .credit.first .printuser")
            .map { it.userName() }.filter { it.isNotEmpty() }.distinct().map { Credit(it) }

    private fun names(text: String) = text.split(BETWEEN_NAMES).map { it.trim() }.filter { it.isNotEmpty() }

    private fun license(citation: Element): String? = citation.select("a").firstNotNullOfOrNull { link ->
        LICENSE.find(link.attr("href"))?.destructured?.let { (kind, version) -> "CC ${kind.uppercase()} $version" }
    }

    /** Wikidot writes times as a class: `time_` and the seconds since 1970. */
    private fun time(date: Element): String? = date.classNames().firstOrNull { it.startsWith("time_") }
        ?.removePrefix("time_")?.toLongOrNull()?.takeIf { it in POSSIBLE_TIMES }?.let { Instant.ofEpochSecond(it).toString() }

    private companion object {
        /** What the footer of every page names, unless the page says otherwise. */
        const val WIKI_LICENSE = "CC BY-SA 3.0"

        /** 1970 to 2100. */
        val POSSIBLE_TIMES = 0..4_102_444_800

        val BY = Regex("""["”]\s*by (.+?), from the""")
        val ROLE = Regex(""",? (?:and |then )*(rewritten|translated) by """)
        val BETWEEN_NAMES = Regex(""", & |, and | & | and |, """)
        val LICENSE = Regex("""creativecommons\.org/licenses/([a-z-]+)/([\d.]+)""")
        val NUMBERED = Regex("""scp-(\d+(?:-[a-z0-9]+)*)""")
        val CLASSES = ObjectClass.entries.associateBy { it.name.lowercase() } + ("esoteric-class" to ObjectClass.ESOTERIC)
        val TYPES = mapOf(
            "scp" to ArticleType.SCP,
            "tale" to ArticleType.TALE,
            "goi-format" to ArticleType.GOI_FORMAT,
            "hub" to ArticleType.HUB,
            "supplement" to ArticleType.SUPPLEMENT,
        )
    }
}

private fun rating(page: Document) = page.selectFirst(".rate-points .number")?.text()?.removePrefix("+")?.toIntOrNull()

/** The page's style blocks, from its head and its content, in their order. Imported sheets aren't fetched. */
internal fun stylesOf(page: Element): Styles = Styles(page.select("style").map { readStyles(it.data()) })
