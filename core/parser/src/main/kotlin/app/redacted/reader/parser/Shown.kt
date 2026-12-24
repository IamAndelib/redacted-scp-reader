package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.parser.css.ANIMATED
import app.redacted.reader.parser.css.COUNTED
import app.redacted.reader.parser.css.GONE
import app.redacted.reader.parser.css.LEFT
import app.redacted.reader.parser.css.PLACED
import app.redacted.reader.parser.css.REVEALED
import app.redacted.reader.parser.css.TARGET
import app.redacted.reader.parser.css.UNMARKED
import org.jsoup.nodes.Element

/** A part the reader can't draw, with a hint to find it in the original: its first words, else its picture, else its address. */
internal fun withheld(element: Element): Block.Unsupported {
    val words = element.shownText().replace(Regex("\\s+"), " ").trim()
    val picture = (element.selectFirst("img[src]") ?: element.takeIf { it.normalName() == "img" })?.fileName()?.ifBlank { null }
    val hint = when {
        words.length >= FEW_WORDS -> words.take(HINT).trimEnd()
        picture != null -> picture
        else -> words.ifBlank { null } ?: element.attr("src").ifBlank { null }
    }
    return Block.Unsupported(handedOn(element), hint)
}

/** The part's HTML without what the page hides and without the marks the page's styles left. */
private fun handedOn(element: Element): String = element.clone().apply {
    // A hidden footnote list or credits window is still read, as everywhere else on the page.
    select("*").filter { it != this && it.isHidden() && !it.`is`(KEPT_HIDDEN) }.forEach { hidden ->
        hidden.select(KEPT_HIDDEN).forEach(hidden::before)
        hidden.remove()
    }
    (listOf(this) + select("*")).forEach { part -> MARKS.forEach(part::removeAttr) }
}.outerHtml()

private val MARKS = listOf(GONE, REVEALED, PLACED, COUNTED, TARGET, LEFT, UNMARKED, ANIMATED, LINKED_WORDS)

/** A part to offer from the original, unless it shows nothing there either. */
internal fun offered(element: Element): List<Block> = if (element.showsNothing()) emptyList() else listOf(withheld(element))

/** No words and only see-through pictures, such as an invisible button stretched over a link. */
internal fun Element.showsNothing(): Boolean {
    val pictures = select("img")
    return text().isBlank() && pictures.isNotEmpty() && select("iframe, video, audio, svg, canvas, object, embed").isEmpty() &&
        pictures.all { SeeThrough.matches(it.fileName()) }
}

/** The name of the file a picture shows, without its folder and query. */
private fun Element.fileName(): String = attr("src").substringAfterLast('/').substringBefore('?')

private val SeeThrough = Regex("""(?:[A-Za-z0-9_.-]*[-_])?(?:blank|transparent|spacer|clear|pixel)\.(?:png|gif)""", RegexOption.IGNORE_CASE)

/** Shorter than this, a part's words may well stand elsewhere on the page too. */
private const val FEW_WORDS = 12
private const val HINT = 60

/**
 * Hidden on the wiki too, by the page's CSS or the part's own style: its theme's code, pictures for lists of pages,
 * leftovers of templates, a hidden row, cell or point of a list. What a touch or a check box shows on the wiki isn't
 * hidden: the reader can't touch it here. A fold's body and a tab's panel are read by their fold and tabs.
 */
internal fun Element.isHidden(): Boolean = hasAttr(GONE) && !hasAttr(REVEALED)

/** Hidden at rest, shown by a touch, a pointer or a check box on the wiki. */
internal fun Element.isRevealed(): Boolean = hasAttr(REVEALED)

/** The element or a part inside it is shown only by a touch. */
internal fun Element.showsOnTouch(): Boolean = isRevealed() || selectFirst("[$REVEALED]") != null

/** The element's words, without those of hidden parts inside it. */
internal fun Element.shownText(): String = when {
    isHidden() -> ""
    selectFirst("[$GONE]") == null -> text()
    else -> clone().apply { select("*").filter { it != this && it.isHidden() }.forEach { it.remove() } }.text()
}

/** Hidden parts that are read all the same: the footnote list and the credits window. */
private const val KEPT_HIDDEN = ".footnotes-footer, #u-credit-view"
