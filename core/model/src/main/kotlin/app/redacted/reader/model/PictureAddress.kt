package app.redacted.reader.model

import java.net.URI
import java.net.URISyntaxException

/** Where a picture lies. [url] is always encrypted. Pictures that aren't [onWiki] wait until the reader asks for them. */
data class PictureAddress(val url: String, val host: String, val onWiki: Boolean)

private val WikiServers = listOf(".wdfiles.com", ".wikidot.com")
private val PublicName = Regex("""(?:[a-z0-9-]+\.)+[a-z][a-z0-9-]*""")

/** Endings that only exist inside a home or office network. */
private val PrivateNames = listOf(".local", ".localhost", ".internal", ".lan", ".home", ".home.arpa")
private val NotAllowed = Regex("""[ "<>\\^`{|}\[\]]|%(?![0-9a-fA-F]{2})""")

/** The address of a picture as a page writes it. Null for anything but a plain public web address. */
fun pictureAddress(src: String): PictureAddress? {
    val written = src.trim().replace(NotAllowed) { "%%%02X".format(it.value.single().code) }
    if (written.isEmpty()) return null
    val address = try {
        URI("https://scp-wiki.wikidot.com/").resolve(URI(written))
    } catch (_: URISyntaxException) {
        return null
    }
    val host = address.host?.lowercase() ?: return null
    val plainPort = when (address.scheme?.lowercase()) {
        "https" -> 443
        "http" -> 80
        else -> return null
    }
    if (address.rawUserInfo != null || (address.port != -1 && address.port != plainPort)) return null
    if (!PublicName.matches(host) || PrivateNames.any(host::endsWith)) return null
    val path = address.rawPath.orEmpty().ifEmpty { "/" } + address.rawQuery?.let { "?$it" }.orEmpty()
    // Two slashes at the start would read as the name of another server.
    if (path.startsWith("//")) return null
    return PictureAddress("https://$host" + URI(path).toASCIIString(), host, onWiki = WikiServers.any(host::endsWith))
}
