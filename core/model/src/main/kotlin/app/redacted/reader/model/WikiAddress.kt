package app.redacted.reader.model

import java.net.URI
import java.net.URISyntaxException

private const val WIKI = "https://scp-wiki.wikidot.com"

/** The wiki's address, and those it had before: many older links still use them, and they lead to the same pages. */
private val WikiHosts =
    setOf("scp-wiki.wikidot.com", "scpwiki.com", "www.scpwiki.com", "www.scp-wiki.wikidot.com", "scp-wiki.net", "www.scp-wiki.net")

/** Wikidot's own pages, about its users and itself. */
private const val WIKIDOT = "www.wikidot.com"
private val Number = Regex("""(?:scp[\s-]*)?0*(\d{1,4})((?:-[a-z0-9]+)*)""")
private val Slug = Regex("[a-z0-9_-]{1,100}")
private val Sound = Regex("""\.(mp3|ogg|oga|opus|wav|m4a|flac)$""", RegexOption.IGNORE_CASE)

/** The page a typed number stands for, such as `scp-049` for "SCP 49". Null when [input] isn't a number. */
fun slugFor(input: String): String? {
    val (number, suffix) = Number.matchEntire(input.trim().lowercase())?.destructured ?: return null
    return "scp-${number.padStart(3, '0')}$suffix"
}

/** Whether [name] can be the name of a page. Anything else is never asked for. */
fun isSlug(name: String): Boolean = Slug.matches(name)

/** The site an address leads to, such as "scpwiki.com", as a reader would name it. Null when [url] isn't an address. */
fun siteOf(url: String?): String? = try {
    url?.let { URI(it.trim()).host }?.removePrefix("www.")
} catch (_: URISyntaxException) {
    null
}

/** Where readers find the original page, or the one of a later [part]. */
fun sourceUrl(slug: String, part: Int = 0): String = "https://scpwiki.com/$slug" + if (part > 0) "/offset/$part" else ""

/** What happens when someone taps a link in an article. */
sealed interface LinkTarget {
    /** Another page of the wiki, shown in the app. */
    data class File(val slug: String) : LinkTarget

    /** Anything else on the web, opened in the browser. */
    data class Web(val url: String) : LinkTarget

    /** A sound file: played in the app. */
    data class Audio(val url: String) : LinkTarget

    /** Words on the same page, by their mark: see [placeOf]. */
    data class Mark(val name: String) : LinkTarget

    /** Nothing: the link only works with the wiki's scripts, is broken, or isn't a web address. */
    data object None : LinkTarget
}

fun linkTarget(href: String): LinkTarget {
    // Some links have a sign too many at their end, left over from how the wiki writes them.
    val link = href.trim().trimEnd('|')
    if (link.startsWith("#")) return link.trimStart('#').takeIf { it.isNotEmpty() }?.let(LinkTarget::Mark) ?: LinkTarget.None
    if (link.isEmpty()) return LinkTarget.None
    val address = try {
        URI("$WIKI/").resolve(URI(link))
    } catch (_: URISyntaxException) {
        return LinkTarget.None
    }
    val host = address.host?.lowercase()
    val scheme = address.scheme?.lowercase()
    if (host == null || scheme !in setOf("http", "https")) return LinkTarget.None
    val page = address.path.orEmpty().trim('/').lowercase()
    return if (host in WikiHosts && address.query == null && isSlug(page)) {
        LinkTarget.File(page)
    } else if (Sound.containsMatchIn(address.path.orEmpty())) {
        // The app fetches sounds itself, and sends nothing in the clear.
        LinkTarget.Audio("https" + address.toString().drop(address.scheme.length))
    } else {
        // Android knows web addresses only by a scheme in small letters.
        LinkTarget.Web(scheme + address.toString().drop(address.scheme.length))
    }
}

/** The part of the file [slug] that a link leads to: 2 for `/scp-0000/offset/2`, 0 for its first page. Null for any other link. */
fun partLinked(href: String, slug: String): Int? {
    val address = try {
        URI("$WIKI/").resolve(URI(href.trim()))
    } catch (_: URISyntaxException) {
        return null
    }
    val path = address.path.orEmpty().lowercase().split('/').filter { it.isNotEmpty() }
    val at = path.indexOf("offset")
    if (address.host?.lowercase() !in WikiHosts || path.firstOrNull() != slug || at < 1) return null
    return path.getOrNull(at + 1)?.toIntOrNull()?.takeIf { it >= 0 }
}

/**
 * A file on another wiki, such as a branch in another language, by its address without the scheme:
 * `scp-int.wikidot.com/scp-es-090`. Null for this wiki's own files and for any other page.
 */
fun outsideFile(url: String): String? {
    val address = try {
        URI(url.trim())
    } catch (_: URISyntaxException) {
        return null
    }
    val host = address.host?.lowercase() ?: return null
    val page = address.path.orEmpty().trim('/').lowercase()
    val isWiki = (host.endsWith(".wikidot.com") && host != WIKIDOT) || host == "scpfoundation.net"
    return "$host/$page".takeIf { isWiki && host !in WikiHosts && address.query == null && isSlug(page) }
}

/** What a page of the web is called before it is there: a file of another wiki by its name, any other page by its site's. */
fun pageName(url: String): String = outsideFile(url)?.let { fileName(it.substringAfter('/')) } ?: siteOf(url).orEmpty()
