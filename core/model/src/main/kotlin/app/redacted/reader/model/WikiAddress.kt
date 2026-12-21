package app.redacted.reader.model

import java.net.URI
import java.net.URISyntaxException

private const val WIKI = "https://scp-wiki.wikidot.com"
private val WikiHosts = setOf("scp-wiki.wikidot.com", "scpwiki.com", "www.scpwiki.com")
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

/** Where readers find the original page. */
fun sourceUrl(slug: String): String = "https://scpwiki.com/$slug"

/** What happens when someone taps a link in an article. */
sealed interface LinkTarget {
    /** Another page of the wiki, shown in the app. */
    data class File(val slug: String) : LinkTarget

    /** Anything else on the web, opened in the browser. */
    data class Web(val url: String) : LinkTarget

    /** A sound file: played in the app. */
    data class Audio(val url: String) : LinkTarget

    /** Nothing: the link only works with the wiki's scripts, is broken, or isn't a web address. */
    data object None : LinkTarget
}

fun linkTarget(href: String): LinkTarget {
    val link = href.trim()
    if (link.isEmpty() || link.startsWith("#")) return LinkTarget.None
    val address = try {
        URI("$WIKI/").resolve(URI(link))
    } catch (_: URISyntaxException) {
        return LinkTarget.None
    }
    val host = address.host?.lowercase()
    val scheme = address.scheme?.lowercase()
    if (host == null || scheme !in setOf("http", "https")) return LinkTarget.None
    val page = address.path.orEmpty().removePrefix("/").lowercase()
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
