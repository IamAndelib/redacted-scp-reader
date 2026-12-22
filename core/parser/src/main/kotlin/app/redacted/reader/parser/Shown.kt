package app.redacted.reader.parser

import app.redacted.reader.model.Block
import org.jsoup.nodes.Element

/** A part the reader can't draw, with a hint to find it in the original: its first words, or else its picture. */
internal fun withheld(element: Element): Block.Unsupported {
    val words = element.text().replace(Regex("\\s+"), " ").trim()
    val picture = element.selectFirst("img[src]")?.attr("src")?.substringAfterLast('/')?.substringBefore('?')?.ifBlank { null }
        ?: element.takeIf { it.normalName() == "img" }?.attr("src")?.substringAfterLast('/')?.ifBlank { null }
    val hint = when {
        words.length >= FEW_WORDS -> words.take(HINT).trimEnd()
        picture != null -> picture
        else -> words.ifBlank { null }
    }
    return Block.Unsupported(element.outerHtml(), hint)
}

/** A part to offer from the original, unless it shows nothing there either. */
internal fun offered(element: Element): List<Block> = if (element.showsNothing()) emptyList() else listOf(withheld(element))

/** No words and only see-through pictures, such as an invisible button stretched over a link. */
internal fun Element.showsNothing(): Boolean {
    val pictures = select("img")
    return text().isBlank() && pictures.isNotEmpty() && select("iframe, video, audio, svg, canvas, object, embed").isEmpty() &&
        pictures.all { SeeThrough.matches(it.attr("src").substringAfterLast('/').substringBefore('?')) }
}

private val SeeThrough = Regex("""(?:[\w.-]*[-_])?(?:blank|transparent|spacer|clear|pixel)\.(?:png|gif)""", RegexOption.IGNORE_CASE)

/** Shorter than this, a part's words may well stand elsewhere on the page too. */
private const val FEW_WORDS = 12
private const val HINT = 60

/**
 * Hidden on the wiki too, by the page's own `display: none`: its theme's code, pictures for lists of pages, leftovers of
 * templates; also a hidden row, cell or point of a list. A fold's body and a tab's panel are hidden until chosen; their
 * fold and tabs read them.
 */
internal fun Element.isHidden(): Boolean = // The last word on display counts, as in a browser.
    style("display")?.substringBefore('!')?.trim().equals("none", ignoreCase = true) &&
        !hasClass("collapsible-block-unfolded") && !id().startsWith("wiki-tab-")
