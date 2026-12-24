package app.redacted.reader.parser.css

import app.redacted.reader.parser.INLINE
import org.jsoup.nodes.Element

/** Past this far to the left, indented text is out of sight (the old way to put a picture in place of words). */
private const val AWAY = -999.0

/** What the inherited properties do to an element's own text. */
internal data class TextLook(
    val invisible: Boolean = false,
    val clearColor: Boolean = false,
    /** Set by `-webkit-text-fill-color`, which paints over the color; null when it follows the color. */
    val clearFill: Boolean? = null,
    /** A background is painted through the text (`background-clip: text`): see-through text shows it. */
    val gradient: Boolean = false,
    val noSize: Boolean = false,
    val away: Boolean = false,
) {
    /** Why the text can't be seen, or null. */
    val hiddenBy: String? = when {
        invisible -> "visibility"
        (clearFill ?: clearColor) && !gradient -> "color"
        noSize -> "font-size"
        away -> "text-indent"
        else -> null
    }
}

/** Reads what the cascade decided into whether a part shows. */
internal class Looks(private val cascade: Cascade, private val keyframes: Set<String>) {
    private val grid = GridOrder(cascade)

    private fun Element.get(property: String, pseudo: String?, engaged: Boolean) =
        cascade.value(this, property, pseudo, engaged)?.trim()?.lowercase()

    /** Why the element (or its [pseudo] part) and all inside it are gone, or null when it shows. */
    fun gone(element: Element, engaged: Boolean, pseudo: String? = null): String? {
        fun v(property: String) = element.get(property, pseudo, engaged)
        val moving = animated(element, engaged, pseudo)
        return when {
            v("display") == "none" -> "display"

            moving -> null

            zeroNumber(v("opacity")) -> "opacity"

            flattened(v("transform")) || v("scale")?.split(' ')?.any { zeroNumber(it) } == true -> "transform"

            inline(element, v("display")) -> clippedOrNull(::v)

            folded(v("height"), v("overflow-y"), v("min-height"), v("padding-top"), v("padding-bottom")) ||
                folded(v("max-height"), v("overflow-y"), v("min-height"), v("padding-top"), v("padding-bottom")) -> "height"

            folded(v("width"), v("overflow-x"), v("min-width"), v("padding-left"), v("padding-right")) ||
                folded(v("max-width"), v("overflow-x"), v("min-width"), v("padding-left"), v("padding-right")) -> "width"

            else -> clippedOrNull(::v)
        }
    }

    private fun clippedOrNull(v: (String) -> String?): String? =
        "clip".takeIf { clipped(v("position"), v("clip"), v("clip-path"), v("width"), v("height"), v("overflow-x")) }

    /** The look of the element's own text, from its [parent]'s and what the element sets. */
    fun text(element: Element, parent: TextLook, engaged: Boolean, pseudo: String? = null): TextLook {
        fun v(property: String) = element.get(property, pseudo, engaged)
        val moving = animated(element, engaged, pseudo)
        return TextLook(
            invisible = !moving && inherited(v("visibility"), parent.invisible) { it == "hidden" || it == "collapse" },
            clearColor = if (v("color") == "currentcolor") parent.clearColor else inherited(v("color"), parent.clearColor, ::clear),
            clearFill = when (val fill = v("-webkit-text-fill-color")) {
                null, "inherit", "unset" -> parent.clearFill
                "initial", "revert", "currentcolor" -> null
                else -> clear(fill)
            },
            gradient = parent.gradient || v("background-clip")?.contains("text") == true,
            noSize = inherited(v("font-size"), parent.noSize) { zeroLength(it) || (relative(it) && parent.noSize) },
            away = inherited(v("text-indent"), parent.away) { (length(it) ?: 0.0) <= AWAY },
        )
    }

    /** Why the element is out of reading order, or null: placed on its own, moved, or the container turns its row. */
    fun placed(element: Element): String? = when {
        element.get("position", null, false) in setOf("absolute", "fixed") -> "position"
        element.get("order", null, false)?.toDoubleOrNull()?.let { it != 0.0 } == true -> "order"
        grid.turns(element) -> "grid"
        element.get("flex-direction", null, false)?.contains("reverse") == true -> "reverse"
        else -> null
    }

    /** Whether a list's [item] has neither the browser's dot or number nor a mark the page writes itself. */
    fun unmarked(item: Element): Boolean {
        val display = item.get("display", null, false)
        // A browser gives each list its mark anew: what is set further out doesn't count.
        val mark = listOfNotNull(item, item.parent()).firstNotNullOfOrNull {
            it.get("list-style-type", null, false)?.takeIf { type ->
                type !=
                    "inherit"
            }
        }
        val own = content(item, "before")?.trim()?.trim('"', '\'')
        return (mark == "none" || (display != null && display !in LIST_ITEM)) && (own.isNullOrBlank() || own == "none" || own == "normal")
    }

    /** What the element's [pseudo] part (`before`, `after`) is set to write, as written in the CSS. */
    fun content(element: Element, pseudo: String): String? = cascade.value(element, "content", pseudo)

    /** Runs one of the page's own animations: it may start hidden, and then show. */
    fun animated(element: Element, engaged: Boolean = false, pseudo: String? = null): Boolean =
        cascade.value(element, "animation-name", pseudo, engaged)?.split(' ', ',')?.any { it.trim() in keyframes } == true
}

private val LIST_ITEM = setOf("list-item", "none", "revert", "revert-layer")

/** An inherited property: the parent's look unless the element sets its own. */
private fun inherited(value: String?, parent: Boolean, own: (String) -> Boolean): Boolean = when (value) {
    null, "inherit", "unset" -> parent
    "initial", "revert", "revert-layer" -> false
    else -> own(value)
}

private fun zeroNumber(value: String?): Boolean = value?.removeSuffix("%")?.toDoubleOrNull() == 0.0

private fun length(value: String): Double? {
    val number = Regex("""^([+-]?\d*\.?\d+)(px|em|rem|%)?$""").find(value.trim()) ?: return null
    val amount = number.groupValues[1].toDouble()
    return if (number.groupValues[2] == "em" || number.groupValues[2] == "rem") amount * EM else amount
}

private fun zeroLength(value: String?): Boolean = value != null && Regex("""^[+-]?0*\.?0+[a-z%]*$""").matches(value)

/** A size that follows the parent's: em, percent, ex, ch, `smaller` and `larger`. */
private fun relative(size: String) = size == "smaller" || size == "larger" || Regex("""^[\d.]+(em|%|ex|ch)$""").matches(size)

private fun flattened(transform: String?): Boolean = transform != null &&
    Regex("""scale[xy]?\(([^)]*)\)""").findAll(transform).any { call -> call.groupValues[1].split(',', ' ').any { zeroNumber(it.trim()) } }

/** No room on one side, with what overflows cut off, and nothing (a minimum, padding) that gives room back. */
private fun folded(size: String?, overflow: String?, least: String?, before: String?, after: String?): Boolean =
    zeroLength(size) && (overflow == "hidden" || overflow == "clip") &&
        listOf(least, before, after).all { it == null || it == "auto" || it == "none" || zeroLength(it) }

/** Put out of the flow and cut down to nothing: the way to keep words for screen readers only. */
private fun clipped(position: String?, clip: String?, clipPath: String?, width: String?, height: String?, overflow: String?): Boolean {
    if (position != "absolute" && position != "fixed") return false
    val rect = clip?.let { Regex("""rect\(([^)]*)\)""").find(it) }?.groupValues?.get(1)?.split(',', ' ')?.filter { it.isNotBlank() }
    val tiny = listOf(width, height).all { it != null && (length(it) ?: 2.0) <= 1.0 } && overflow == "hidden"
    // A rectangle with its top on its bottom, or its left on its right, shows nothing.
    val empty = rect?.size == 4 && (rect[0] == rect[2] || rect[1] == rect[3])
    return empty ||
        clipPath?.let { insetCloses(it) || "circle(0" in it } == true || tiny
}

/** An `inset()` whose top and bottom, or left and right, meet: `inset(50%)`, `inset(0 50%)`, `inset(60% 0 40%)`. */
private fun insetCloses(clipPath: String): Boolean {
    val inside = Regex("""inset\(([^)]*)\)""").find(clipPath)?.groupValues?.get(1)?.substringBefore(" round") ?: return false
    val sides = inside.trim().split(Regex("\\s+")).map { if (it.endsWith('%')) it.dropLast(1).toDoubleOrNull() ?: 0.0 else 0.0 }
    val top = sides.getOrElse(0) { 0.0 }
    val right = sides.getOrElse(1) { top }
    val bottom = sides.getOrElse(2) { top }
    val left = sides.getOrElse(3) { right }
    return top + bottom >= FULL || left + right >= FULL
}

private const val FULL = 100.0

/**
 * A part in the line of text: its height and width are its words', whatever the page sets. `initial` and `unset` make
 * any part a line, `revert` gives it back its tag's own display.
 */
private fun inline(element: Element, display: String?): Boolean = when (display) {
    "inline", "initial", "unset" -> true
    null, "revert", "revert-layer" -> element.normalName() in INLINE
    else -> false
}

/** A color with no alpha: `transparent`, `#0000`, `#rrggbb00`, `rgb(… / 0)`, `rgba(…, 0)` and the like. */
internal fun clear(color: String): Boolean {
    val c = color.trim().lowercase()
    val args = c.substringAfter('(', "").substringBeforeLast(')', "")
    val alpha = when {
        c.startsWith('#') -> c.drop(1).let {
            if (it.length == 4) {
                it.takeLast(1)
            } else if (it.length == 8) {
                it.takeLast(2)
            } else {
                null
            }
        }

        '/' in args -> args.substringAfterLast('/').trim()

        args.split(',').size == 4 -> args.split(',').last().trim()

        else -> null
    }
    return c == "transparent" || (alpha != null && (alpha.trimStart('0').isEmpty() || zeroNumber(alpha)))
}
