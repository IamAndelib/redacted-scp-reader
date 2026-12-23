package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.linkTarget
import app.redacted.reader.model.pictureAddress
import org.jsoup.nodes.Element

/** What a frame can show without a word. */
internal const val SHOWN = "img, picture, svg, canvas, video, iframe, object, embed, input, button, a"

/** The video or sound of a player in the page, when the app can play it by itself. */
internal fun player(element: Element): Block? {
    val sources = (listOf(element) + element.select("source")).flatMap {
        listOf(it.attr("src"), it.attr("file"))
    }.filter { it.isNotBlank() }
    if (element.normalName() != "video") return sources.firstNotNullOfOrNull(::soundAt)?.let { Block.Sound(it, "") }
    val own = sources.mapNotNull(::onWiki)
    val tape = own.firstOrNull { it.substringBefore('?').endsWith(".mp4", ignoreCase = true) } ?: own.firstOrNull() ?: return null
    return Block.Footage(tape, onWiki(element.attr("poster")))
}

/** The sound that the frame [html] plays. Null when it holds anything besides one player: nothing of it may get lost. */
internal fun soundIn(html: String): String? {
    val body = readHtml(html).body()
    val player = body.select("audio, audio-player").singleOrNull() ?: return null
    val source = listOf(player.attr("file"), player.attr("src"), player.selectFirst("source")?.attr("src").orEmpty())
        .firstOrNull { it.isNotBlank() } ?: return null
    player.remove()
    body.select("script, style").remove()
    return if (body.text().isNotBlank() || body.selectFirst(SHOWN) != null) null else soundAt(source)
}

/** What a player plays is a sound, whatever its file is called. */
private fun soundAt(source: String): String? = (linkTarget(source) as? LinkTarget.Audio)?.url
    ?: (linkTarget(source) as? LinkTarget.Web)?.url?.replaceFirst("http:", "https:")

/** The encrypted address of a file on the wiki's servers, else null. The rule for pictures holds for every file. */
internal fun onWiki(address: String): String? = address.ifBlank { null }?.let(::pictureAddress)?.takeIf { it.onWiki }?.url
