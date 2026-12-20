package app.redacted.reader.model

import java.net.URI
import java.net.URISyntaxException

private const val WIKI = "https://scp-wiki.wikidot.com"
private val WikiHosts = setOf("scp-wiki.wikidot.com", "scpwiki.com", "www.scpwiki.com")
private val Number = Regex("""(?:scp[\s-]*)?0*(\d{1,4})((?:-[a-z0-9]+)*)""")
private val Slug = Regex("[a-z0-9_-]+")

/** The page a typed number stands for, such as `scp-049` for "SCP 49". Null when [input] isn't a number. */
fun slugFor(input: String): String? {
    val (number, suffix) = Number.matchEntire(input.trim().lowercase())?.destructured ?: return null
    return "scp-${number.padStart(3, '0')}$suffix"
}

/** Where readers find the original page. */
fun sourceUrl(slug: String): String = "https://scpwiki.com/$slug"

/** What happens when someone taps a link in an article. */
sealed interface LinkTarget {
    /** Another page of the wiki, shown in the app. */
    data class File(val slug: String) : LinkTarget

    /** Anything else on the web, opened in the browser. */
    data class Web(val url: String) : LinkTarget

    /** Nothing: the link only works with the wiki's scripts, is broken, or isn't a web address. */
    data object None : LinkTarget
}

fun linkTarget(href: String): LinkTarget {
    if (href.isBlank() || href.startsWith("#")) return LinkTarget.None
    val address = try {
        URI("$WIKI/").resolve(URI(href.trim()))
    } catch (_: URISyntaxException) {
        return LinkTarget.None
    }
    val host = address.host?.lowercase()
    if (host == null || address.scheme?.lowercase() !in setOf("http", "https")) return LinkTarget.None
    val page = address.path.orEmpty().removePrefix("/").lowercase()
    return if (host in WikiHosts && address.query == null && Slug.matches(page)) {
        LinkTarget.File(page)
    } else {
        LinkTarget.Web(address.toString())
    }
}
