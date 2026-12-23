package app.redacted.reader.parser

import app.redacted.reader.model.Block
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
    return if (link.opensPicture() && link.shownText().isBlank() && !link.showsNothing()) picture(picture) else null
}

/** A link that leads nowhere but to a picture's own file. */
internal fun Element.opensPicture(): Boolean =
    attr("href").let { it.isBlank() || it == "#" || it.startsWith("javascript:") || PictureAddress.containsMatchIn(it) }

/** The address of a file of the wiki, which may lack an extension, or of a picture anywhere. */
private val PictureAddress =
    Regex("""/local--(?:files|resized-images)/|\.(?:jpe?g|png|gif|webp|svg|avif)(?:[?#]|$)""", RegexOption.IGNORE_CASE)
