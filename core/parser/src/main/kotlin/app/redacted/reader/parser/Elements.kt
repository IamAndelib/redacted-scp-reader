package app.redacted.reader.parser

import app.redacted.reader.model.Block
import org.jsoup.nodes.Element

/** How wide the page shows a picture, in CSS pixels: its `width`, or the width in its style. */
internal fun shownWidth(img: Element): Int? = pixels(img.attr("width")) ?: pixels(img.style("width"))

/** A width such as "300", "300px" or "300.5px"; a share of the page or any other unit says nothing. */
internal fun pixels(value: String?): Int? =
    Regex("""\s*(\d{1,5})(?:\.\d+)?\s*(?:px)?\s*""").matchEntire(value.orEmpty())?.groupValues?.get(1)?.toInt()?.takeIf { it > 0 }

/** The value of one property in an element's style, such as "300px" for width. */
internal fun Element.style(property: String): String? = attr("style")
    .split(';')
    .map { it.split(':', limit = 2) }
    .lastOrNull { it.size == 2 && it[0].trim().equals(property, ignoreCase = true) }
    ?.get(1)
    ?.trim()

/** What a frame shows: a sound that was found in it, a video, or something the reader can't draw. */
internal fun framed(frame: Element): Block =
    frame.attr(SOUND).ifEmpty { null }?.let { Block.Sound(it, frame.attr("src")) } ?: video(frame.attr("src")) ?: withheld(frame)

/** A video of YouTube or Vimeo, from the address of the frame the page shows it in. */
internal fun video(src: String): Block.Video? {
    YouTube.find(src)?.let { return Block.Video(Block.Video.YOUTUBE, it.groupValues[1]) }
    Vimeo.find(src)?.let { return Block.Video(Block.Video.VIMEO, it.groupValues[1]) }
    return null
}

private val YouTube = Regex("""^(?:https?:)?//(?:www\.)?youtube(?:-nocookie)?\.com/embed/([A-Za-z0-9_-]{6,20})(?:[?#].*)?$""")
private val Vimeo = Regex("""^(?:https?:)?//player\.vimeo\.com/video/(\d{1,12})(?:[?#].*)?$""")

/** A size such as "450%"; 100 for anything else. */
internal fun percent(value: String?): Int =
    Regex("""\s*(\d{1,4})(?:\.\d+)?\s*%\s*""").matchEntire(value.orEmpty())?.groupValues?.get(1)?.toInt() ?: 100

/** A wiki account's name, with its small avatar picture in front. */
internal fun Element.isUserName() = normalName() == "span" && hasClass("printuser")

/** The name alone: the avatar is left out, and the account page isn't linked. */
internal fun Element.userName() = (select("a").lastOrNull { it.text().isNotBlank() } ?: this).text().trim()

/** The parts of the credit window that are only its frame: the buttons, the title, and how people voted. */
internal const val CREDIT_WINDOW_PARTS = ".fader, .close-credits, .modalbox > div:first-child:has(> h2), table[class^=rate_]"
