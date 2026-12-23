package app.redacted.reader.parser

import app.redacted.reader.model.Span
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
    var next: Node? = nextSibling()
    while (next is TextNode && next.isBlank) next = next.nextSibling()
    // First what most parts fail at once: this is asked of every part of every page.
    val under = (next as? Element)?.takeIf { it.isUnder() && it.isInText() && listOf(it).haveWords() }
    if (under == null || isUnder()) return null
    val canBeTouched = (normalName() == "span" || className().isNotBlank()) && isInText() && listOf(this).haveWords()
    return if (canBeTouched) Swapped(listOf(this), under) else null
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

/** All its words show only at a touch: its own, or those of the parts in it, a few deep. */
private fun Element.isUnder(deep: Int = 4): Boolean = when {
    isRevealed() -> hasText()
    deep == 0 || childrenSize() == 0 || textNodes().any { !it.isBlank } -> false
    else -> children().all { it.isUnder(deep - 1) || it.childNodeSize() == 0 } && hasText()
}

private fun List<Node>.haveWords() = any {
    if (it is Element) {
        !it.isHidden() && it.shownText().isNotBlank()
    } else {
        it is TextNode &&
            !it.isBlank
    }
}

/** Two sides as one swap. A few pages write the same one twice, inside itself: once is enough. */
internal fun swap(shown: List<Span>, under: List<Span>): Span.Swap =
    (shown.singleOrNull() as? Span.Swap)?.takeIf { it.under == under } ?: Span.Swap(shown, under)
