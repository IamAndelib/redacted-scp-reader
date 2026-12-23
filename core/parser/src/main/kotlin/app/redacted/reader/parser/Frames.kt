package app.redacted.reader.parser

import app.redacted.reader.model.Block
import org.jsoup.nodes.Comment
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/**
 * A frame with a small page of the author's own, kept on the wiki's server under an address made from what is in it.
 * One that was looked into has what was found in front of that address.
 */
private val Frame = Regex("""<iframe[^>]*?\ssrc="(/[a-z0-9:_-]+/html/[0-9a-f-]+)"""", RegexOption.IGNORE_CASE)
private val KnownFrame = Regex("""\s$FOUND="([^"]*)" src="(/[^"]+)"""")

/** What a frame holds is kept under this, in the page itself, so that both stay together on the phone. */
internal const val FOUND = "data-found"

/** What was found starts with one of these; nothing at all for what the reader can neither read nor run. */
private const val PLAYS = "sound:"
private const val READS = "page:"
private const val RUNS = "live:"
private const val EMPTY = "empty:"

/** The addresses of the author's own frames in the page [html], without the server. */
fun ownFrames(html: String): Set<String> = Frame.findAll(html).map { it.groupValues[1] }.toSet()

/** The page with what was [found] in its frames, by the frame's address. A frame that has it already keeps it. */
fun withFound(html: String, found: Map<String, String>): String {
    val known = knownFrames(html)
    return (found - known.keys).entries.fold(html) { page, (frame, what) ->
        val kept = ESCAPES.fold(what) { text, (sign, escape) -> text.replace(sign, escape) }
        page.replace(""" src="$frame"""", """ $FOUND="$kept" src="$frame"""")
    }
}

/** What [withFound] put into the page, by the frame's address. */
fun knownFrames(html: String): Map<String, String> = KnownFrame.findAll(html).associate {
    it.groupValues[2] to ESCAPES.asReversed().fold(it.groupValues[1]) { text, (sign, escape) -> text.replace(escape, sign) }
}

private val ESCAPES = listOf("&" to "&amp;", "\"" to "&quot;", "<" to "&lt;", ">" to "&gt;")

/**
 * What the frame [html] holds, to be kept with the page: a sound, text to read, a program to run, the code of a lock,
 * or nothing that shows.
 * Empty when it can only be offered from the original, such as a program that needs another server than the wiki's.
 */
fun foundIn(html: String): String {
    val sound = soundIn(html)
    val page = readHtml(html)
    val code = page.lockCode()
    val slider = page.sliderPictures()
    return when {
        sound != null -> PLAYS + sound
        code != null -> OPENS_WITH + code
        slider != null -> READS + slider
        page.isProgram() -> if (page.needsOthers()) "" else RUNS
        page.body().showsSomething() -> READS + page.words()
        else -> EMPTY
    }
}

/** The blocks that the frame shows, else the frame itself to find in the original. */
internal fun WikidotParser.framed(frame: Element): List<Block> {
    val found = frame.attr(FOUND)
    val address = frame.attr("src")
    return when {
        found.startsWith(PLAYS) -> listOf(Block.Sound(found.removePrefix(PLAYS), address))
        found.startsWith(RUNS) -> listOf(Block.Live(address))
        found.startsWith(EMPTY) -> asOne(emptyList())
        found.startsWith(READS) -> asOne(another(found.removePrefix(READS)))
        isCarousel(frame) -> listOf(carousel(frame))
        else -> listOf(video(address) ?: withheld(frame))
    }
}

/** The blocks of a frame as one, so that the page has as many before its frames were looked into as after. */
internal fun asOne(blocks: List<Block>): List<Block> = listOf(blocks.singleOrNull() ?: Block.Framed(blocks))

private fun Document.isProgram() = select("script").any { it.data().isNotBlank() || it.hasAttr("src") } || selectFirst("canvas") != null ||
    select("*").any { part -> part.attributes().any { it.key.startsWith("on") } }

/** Whether its scripts or frames come from a server that isn't the wiki's: nothing of those loads in the app. */
private fun Document.needsOthers() = select("script[src], iframe[src]").any { onWiki(it.attr("src")) == null }

private fun Element.showsSomething() =
    text().isNotBlank() || selectFirst(SHOWN) != null || selectFirst("audio, hr, input, textarea") != null

/** The page's own styles and what it shows, without what only the browser needs. */
private fun Document.words(): String {
    val styles = head().select("style").joinToString("") { it.outerHtml() }
    body().forEachNode { if (it is Comment) it.remove() }
    outputSettings().prettyPrint(false)
    return styles + body().html().trim()
}
