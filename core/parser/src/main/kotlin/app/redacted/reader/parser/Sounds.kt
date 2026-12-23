package app.redacted.reader.parser

import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.linkTarget

/**
 * A frame with a small page of the author's own, kept on the wiki's server under an address made from what is in it.
 * One that was looked into has its sound in front of that address, or nothing when it holds something else.
 */
private val Frame = Regex("""<iframe[^>]*?\ssrc="(/[a-z0-9:_-]+/html/[0-9a-f-]+)"""", RegexOption.IGNORE_CASE)
private val KnownFrame = Regex("""\s$SOUND="([^"]*)" src="(/[^"]+)"""")

/** What a frame's sound is kept under, in the page itself, so that both stay together on the phone. */
internal const val SOUND = "data-sound"

/** The addresses of the author's own frames in the page [html], without the server. */
fun ownFrames(html: String): Set<String> = Frame.findAll(html).map { it.groupValues[1] }.toSet()

/** The page with the [sounds] of its frames, by the frame's address; empty for one that holds something else. A frame that has its sound already keeps it. */
fun withSounds(html: String, sounds: Map<String, String>): String {
    val known = knownSounds(html)
    return (sounds - known.keys).entries.fold(html) { page, (frame, sound) ->
        page.replace(""" src="$frame"""", """ $SOUND="${sound.replace("&", "&amp;").replace("\"", "&quot;")}" src="$frame"""")
    }
}

/** What [withSounds] put into the page, by the frame's address. */
fun knownSounds(html: String): Map<String, String> = KnownFrame.findAll(html)
    .associate { it.groupValues[2] to it.groupValues[1].replace("&quot;", "\"").replace("&amp;", "&") }

/** The sound that the frame [html] plays. Null when it holds anything besides one player: nothing of it may get lost. */
fun soundIn(html: String): String? {
    val body = readHtml(html).body()
    val player = body.select("audio, audio-player").singleOrNull() ?: return null
    val source = listOf(player.attr("file"), player.attr("src"), player.selectFirst("source")?.attr("src").orEmpty())
        .firstOrNull { it.isNotBlank() } ?: return null
    player.remove()
    body.select("script, style").remove()
    if (body.text().isNotBlank() || body.selectFirst(SHOWN) != null) return null
    // What a player plays is a sound, whatever its file is called.
    return when (val target = linkTarget(source)) {
        is LinkTarget.Audio -> target.url
        is LinkTarget.Web -> target.url.replaceFirst("http:", "https:")
        else -> null
    }
}

/** What a frame can show without a word. */
private const val SHOWN = "img, picture, svg, canvas, video, iframe, object, embed, input, button, a"
