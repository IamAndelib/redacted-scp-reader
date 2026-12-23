package app.redacted.reader.parser

import app.redacted.reader.model.Block
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** The wiki's boxes for a picture under something that a touch takes away: a blur, a plain cover, noise. */
private val COVERED = listOf("image-blur-reveal", "image-blur-slide-reveal", "image-block-slide-reveal", "image-hover-noise-reveal")

/** The wiki's boxes for a picture that turns into another. */
private val TURNING = listOf("image-change", "image-slide-revealer")

/** A box that does more with its pictures than show them; null for a plain one. */
internal fun WikidotParser.pictureSet(box: Element): Block? = when {
    COVERED.any(box::hasClass) -> image(box.clone().apply { select("iframe").remove() }).let {
        if (it is Block.Image) it.copy(obscured = true) else withheld(box)
    }

    TURNING.any(box::hasClass) -> compare(box)

    else -> null
}

/** Two pictures, the upper one first. Either can be in a frame of the author's own, once that was looked into. */
private fun WikidotParser.compare(box: Element): Block {
    val parts = box.select("img, iframe").map { part ->
        if (part.normalName() == "img") picture(part) else framed(part).singleOrNull()
    }
    val pictures = parts.filterIsInstance<Block.Image>()
    val captions = box.select(".scp-image-caption").filterNot { it.isHidden() }
    val alone = box.shownText() == captions.joinToString(" ") { it.shownText() }.trim()
    val slider = parts.filterIsInstance<Block.Compare>().singleOrNull()
    return when {
        !alone -> withheld(box)

        slider != null && parts.size == pictures.size + 1 && pictures.all {
            slider.holds(it)
        } -> slider.copy(caption = captionSpans(captions))

        parts.size == 2 && pictures.size == 2 -> Block.Compare(pictures[0], pictures[1], captionSpans(captions))

        else -> withheld(box)
    }
}

private fun Block.Compare.holds(picture: Block.Image) = picture.src == first.src || picture.src == second.src

/** The names under which the wiki's own slider keeps its two pictures. */
private val SliderPicture = Regex("""const input(Left|Right)URL = "(https?://[^"]+)"""")

/** The two pictures of the wiki's own slider, as a box this reader knows; null for any other page. */
internal fun Document.sliderPictures(): String? {
    if (selectFirst("#sliderImageParent") == null) return null
    val named = select("script").flatMap { SliderPicture.findAll(it.data()) }.associate { it.groupValues[1] to it.groupValues[2] }
    val pictures = listOf("Left" to "#top-img", "Right" to "#btm-img").mapNotNull { (side, part) ->
        named[side]?.let { Element("img").attr("src", it).attr("alt", selectFirst(part)?.attr("alt").orEmpty().trim()).outerHtml() }
    }
    return if (pictures.size == 2) pictures.joinToString("", "<div class=\"scp-image-block ${TURNING.first()}\">", "</div>") else null
}

/** The address of the wiki's frame that shows pictures in turns, with their names in it. */
private val Carousel = Regex("""component(?::|%3A)carousel/\d+#\?(.*)""", RegexOption.IGNORE_CASE)

/** Whether [frame] is the wiki's own for pictures that take turns. */
internal fun isCarousel(frame: Element) = Carousel.containsMatchIn(frame.attr("src"))

/** A box with pictures that take turns, and its caption. */
internal fun WikidotParser.carouselBox(box: Element): List<Block> {
    val frame: Element = box.select("iframe").singleOrNull()?.takeIf(::isCarousel) ?: return blocks(box)
    val captions = box.select(".carousel-caption").filterNot { it.isHidden() || it.text().startsWith("{$") }
    val alone = box.select("img, video, audio").isEmpty()
    val complete = alone && box.shownText() == box.select(".carousel-caption").joinToString(" ") { it.shownText() }.trim()
    return listOf(if (complete) carousel(frame, captions) else withheld(box))
}

/** Signs that a page may write in code where they part one name from the next. */
private fun String.withPlainSigns() =
    replace("%2C", ",", ignoreCase = true).replace("%3A", ":", ignoreCase = true).replace("%2F", "/", ignoreCase = true)

/** The pictures that the [frame] shows in turns, as a row. One with links stays offered: they would be lost. */
internal fun WikidotParser.carousel(frame: Element, captions: List<Element> = emptyList()): Block {
    val asked = Carousel.find(frame.attr("src"))?.groupValues?.get(1).orEmpty().split('&')
        .associate { it.substringBefore('=') to it.substringAfter('=', "") }.filterValues { it.isNotBlank() && !it.startsWith("{$") }
    val folder = "https://${asked["wiki"] ?: "scp-wiki"}.wdfiles.com/local--files/${asked["page"].orEmpty().lowercase()}/"
    val names = asked["images"].orEmpty().withPlainSigns().split(',').filter { it.isNotBlank() }
    val placeless = "page" !in asked && names.any { "://" !in it }
    val pictures = names.map { name ->
        val src = if ("://" in name) name else folder + name
        Block.Image(src, credit = pictures.find(src))
    }
    val caption = captionSpans(captions)
    return when {
        pictures.isEmpty() || placeless || "links" in asked -> withheld(frame)
        pictures.size == 1 -> pictures.single().copy(caption = caption)
        else -> Block.PictureRow(pictures, caption)
    }
}
