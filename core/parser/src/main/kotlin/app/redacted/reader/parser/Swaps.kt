package app.redacted.reader.parser

import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/** Words the page shows, and the part whose words take their place at a touch. */
internal class Swapped(val shown: List<Node>, val under: Element)

/** The element's own words with their other side, when one of its parts shows only at a touch and the rest is there to touch. */
internal fun Element.swapInside(): Swapped? {
    if (normalName() != "span") return null
    val under =
        childNodes().filterIsInstance<Element>().singleOrNull { it.isUnder() }?.takeIf { it.isInText() && !it.isUnderOfBefore() }
            ?: return null
    return Swapped(childNodes() - under, under).takeIf { it.shown.haveWords() }
}

/**
 * The element with the part right after it, when that one shows only at a touch. Bold or italic words
 * before it, without a name of their own, are a label and nothing to touch.
 */
internal fun Element.swapBeside(): Swapped? {
    val canBeTouched = (normalName() == "span" || className().isNotBlank()) && isInText() && listOf(this).haveWords()
    if (!canBeTouched || isUnder()) return null
    var next: Node? = nextSibling()
    while (next is TextNode && next.isBlank) next = next.nextSibling()
    return (next as? Element)?.takeIf { it.isInText() && it.isUnder() }?.let { Swapped(listOf(this), it) }
}

/** Whether the part is the other side of the one before it, and so is read with that one. */
internal fun Element.isUnderOfBefore(): Boolean = isUnder() && previousElementSibling()?.swapBeside()?.under === this

/** Whether a touch on the wiki shows words here that nothing on this page stands for, see [swapInside] and [swapBeside]. */
internal fun Element.hidesWords(): Boolean {
    if (!showsOnTouch() || isUnderOfBefore()) return false
    val inside = swapInside()
    return when {
        isUnder() -> true
        inside != null -> inside.shown.any { it is Element && it.hidesWords() }
        else -> isRevealed() || children().any { it.hidesWords() }
    }
}

/** Stands in a line of text and holds nothing but text. */
private fun Element.isInText(): Boolean = normalName() in INLINE && children().all { it.isInText() }

/** All its words show only at a touch. */
private fun Element.isUnder(): Boolean =
    hasText() && (isRevealed() || (textNodes().all { it.isBlank } && children().filter { it.hasText() }.all { it.isUnder() }))

private fun List<Node>.haveWords() = any {
    if (it is Element) {
        !it.isHidden() && it.shownText().isNotBlank()
    } else {
        it is TextNode &&
            !it.isBlank
    }
}
