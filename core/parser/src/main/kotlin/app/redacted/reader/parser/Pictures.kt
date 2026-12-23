package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import org.jsoup.nodes.Element

/** A picture on its own, without the wiki's box and caption. */
internal fun WikidotParser.picture(img: Element): Block {
    val src = img.attr("src")
    if (src.isBlank()) return withheld(img)
    return Block.Image(src, emptyList(), pictures.find(src), pictures.description(img.attr("alt"), src), shownWidth(img))
}

/**
 * The picture that a [link] holds, when the link only opens a picture: the app opens it by itself. Null when it leads
 * somewhere else, which would be lost.
 */
internal fun WikidotParser.linkedPicture(link: Element): Block? {
    val picture = link.select("img").singleOrNull() ?: return null
    val opensPicture = link.attr("href").let {
        it.isBlank() || it == "#" || it.startsWith("javascript:") ||
            PictureAddress.containsMatchIn(it)
    }
    return if (opensPicture && link.shownText().isBlank() && !link.showsNothing()) picture(picture) else null
}

/** The wiki's box for a picture, or for a few that do something at a touch. */
internal fun WikidotParser.pictureBox(box: Element): List<Block> = pictureSet(box)?.let(::listOf) ?: framedPicture(box)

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
    val captions = element.select(".scp-image-caption").filterNot { it.isHidden() }
    val picture = element.select("img").singleOrNull()
    val src = picture?.attr("src").orEmpty()
    val complete = element.shownText() == captions.joinToString(" ") { it.shownText() }.trim() &&
        captions.all { it.holdsOnlyText(besides = "p") }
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

/** The address of a file of the wiki, which may lack an extension, or of a picture anywhere. */
private val PictureAddress =
    Regex("""/local--(?:files|resized-images)/|\.(?:jpe?g|png|gif|webp|svg|avif)(?:[?#]|$)""", RegexOption.IGNORE_CASE)
