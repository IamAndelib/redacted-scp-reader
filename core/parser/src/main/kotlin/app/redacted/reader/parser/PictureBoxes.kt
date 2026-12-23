package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import org.jsoup.nodes.Element

/** The wiki's box for a picture, or for a few. */
internal fun WikidotParser.pictureBox(box: Element): List<Block> =
    pictureSet(box)?.let(::listOf) ?: severalPictures(box) ?: framedPicture(box)

/**
 * The pictures of a [box] that holds more than one, in order: its words under the last, and after that a picture that
 * stands for a caption. Null for any other box, and when a link to another page or words beside the pictures would be lost.
 */
private fun WikidotParser.severalPictures(box: Element): List<Block>? {
    val element = box.withoutCloseUp()
    val captions = element.captions()
    val (under, above) = element.ownPictures().partition { picture -> picture.parents().any { it in captions } }
    val whole = element.saysOnly(captions) && element.select("iframe").isEmpty() &&
        element.select("a:has(img)").all { it.opensPicture() || it.parents().any(Element::isUserName) }
    val last = above.lastOrNull()?.let(::picture) as? Block.Image
    if (last == null || !whole || above.size + under.size < 2) return null
    return above.dropLast(1).map(::picture) + last.copy(caption = captionSpans(captions)) + under.map(::picture)
}

private fun Element.captions(): List<Element> = select(".scp-image-caption").filterNot { it.isHidden() }

/** Its pictures without the faces the wiki puts beside its members' names. */
private fun Element.ownPictures(): List<Element> = select("img").filter { img -> img.parents().none(Element::isUserName) }

/** Whether it holds no words but those of its [captions]. */
private fun Element.saysOnly(captions: List<Element>): Boolean = shownText() == captions.joinToString(" ") { it.shownText() }.trim()

/** The wiki's box for one picture, which can hold a frame that was looked into in its place. */
private fun WikidotParser.framedPicture(box: Element): List<Block> {
    val frame: Element = box.select("iframe").singleOrNull() ?: return listOf(image(box))
    val shown = framed(frame)
    if (shown.any { it is Block.Unsupported }) return listOf(withheld(box))
    val caption = blocks(box.clone().apply { select("iframe").remove() })
    val picture = shown.singleOrNull()
    val words = caption.singleOrNull()
    if (picture is Block.Image && picture.caption.isEmpty() && words is Block.Paragraph) return listOf(picture.copy(caption = words.spans))
    return asOne(shown + caption)
}

/** A picture in the wiki's box, with its captions. */
internal fun WikidotParser.image(box: Element): Block {
    val element = box.withoutCloseUp()
    val captions = element.captions()
    val picture = element.ownPictures().singleOrNull()
    val src = picture?.attr("src").orEmpty()
    val complete = element.saysOnly(captions) && captions.all { it.holdsOnlyText(besides = "p") }
    if (src.isBlank() || !complete) return withheld(box)
    return Block.Image(
        src,
        captionSpans(captions),
        pictures.find(src),
        picture?.attr("alt")?.let { pictures.description(it, src) },
        picture?.let(::shownWidth) ?: pixels(element.style("width")),
    )
}

/** Some boxes hold their picture twice, the second one to fill the screen at a touch, with a mark that closes it. */
private fun Element.withoutCloseUp(): Element =
    if (hasClass("image-click-fullscreen")) clone().apply { select(".image-click-fullscreen-image, .mobile-exit").remove() } else this

internal fun WikidotParser.captionSpans(captions: List<Element>): List<Span> {
    val paragraphs = captions.flatMap { it.select("p").ifEmpty { listOf(it) } }
    return paragraphs.map { spans(it.childNodes()).trimmed() }.filter { it.isNotEmpty() }
        .reduceOrNull { all, next -> all + Span.LineBreak + next }.orEmpty()
}
