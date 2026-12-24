package app.redacted.reader.parser.css

/** The properties that decide whether, and how, a part shows; every other property is left alone. */
internal val ASKED = setOf(
    "display", "visibility", "opacity", "color", "-webkit-text-fill-color", "background-clip", "font-size", "height",
    "max-height", "min-height", "width", "max-width", "min-width", "overflow-x", "overflow-y", "padding-top", "padding-bottom",
    "padding-left", "padding-right",
    "transform", "scale", "position", "clip", "clip-path", "text-indent", "animation-name", "content", "order",
    "flex-direction", "list-style-type", "grid-row-start", "grid-row-end", "grid-column-start",
)

/** The words every property takes: `inherit`, `initial` and the like. */
internal val WIDE_KEYWORDS = setOf("initial", "inherit", "unset", "revert", "revert-layer")
private val SIZE_WORDS = setOf(
    "xx-small", "x-small", "small", "medium", "large", "x-large", "xx-large", "xxx-large", "smaller", "larger",
)

/** The asked properties a declaration sets, its shorthands taken apart; custom properties (`--name`) are kept too. */
internal fun longhands(declaration: Declaration): List<Pair<String, String>> {
    val (property, value) = declaration.property to declaration.value
    return when {
        property in ASKED || property.startsWith("--") -> listOf(property to value)

        property == "-webkit-background-clip" -> listOf("background-clip" to value)

        property == "overflow" -> twoWays(value).let { (x, y) -> listOf("overflow-x" to x, "overflow-y" to y) }

        property == "padding" -> sides(value).let { (top, right, bottom, left) ->
            listOf("padding-top" to top, "padding-right" to right, "padding-bottom" to bottom, "padding-left" to left)
        }

        property == "list-style" -> listOf("list-style-type" to listMark(value))

        property == "font" -> listOfNotNull(fontSize(value)?.let { "font-size" to it })

        property == "animation" -> listOf("animation-name" to value)

        property == "flex-flow" -> listOf("flex-direction" to value)

        property == "grid-row" -> lines(value).let { listOf("grid-row-start" to it[0], "grid-row-end" to (it.getOrNull(1) ?: "auto")) }

        property == "grid-column" -> listOf("grid-column-start" to lines(value)[0])

        // One name stands for the whole area; of numbers, those left out are for the grid to choose.
        property == "grid-area" -> lines(value).let {
            listOf(
                "grid-row-start" to it[0],
                "grid-column-start" to (it.getOrNull(1) ?: "auto"),
                "grid-row-end" to (it.getOrNull(2) ?: "auto"),
            )
        }

        property == "all" && value.lowercase() in WIDE_KEYWORDS -> ASKED.map { it to value }

        else -> emptyList()
    }
}

/** `list-style: none inside`: whether it leaves the mark out; which mark it is makes no difference here, and a picture is one too. */
private fun listMark(value: String): String = when {
    value.lowercase() in WIDE_KEYWORDS || "var(" in value -> value
    "url(" !in value && words(value).any { it.equals("none", ignoreCase = true) } -> "none"
    else -> "disc"
}

/** The lines of a grid that a shorthand names, in the order it names them. */
private fun lines(value: String) = value.split('/').map { it.trim() }

private fun words(value: String) = if ("var(" in value) listOf(value) else value.splitOutside(' ').filter { it.isNotBlank() }

/** `overflow: hidden auto` sets the two ways in order; one word sets both. */
private fun twoWays(value: String): Pair<String, String> = words(value).let { it.first() to it.getOrElse(1) { _ -> it.first() } }

/** `padding: 1px 2px 3px 4px` is top, right, bottom, left; fewer words repeat as in CSS. */
private fun sides(value: String): List<String> = words(value).let { w ->
    val top = w.first()
    val right = w.getOrElse(1) { top }
    listOf(top, right, w.getOrElse(2) { top }, w.getOrElse(3) { right })
}

/** The size in a `font` shorthand (`bold 0/0 a`, `12px/1.5 serif`); a system font such as `caption` has a normal size. */
private fun fontSize(value: String): String? = when {
    value.lowercase() in WIDE_KEYWORDS || "var(" in value -> value

    else -> words(value).map { it.substringBefore('/') }.firstOrNull {
        it.firstOrNull()?.let { c -> c.isDigit() || c == '.' } == true ||
            it.lowercase() in SIZE_WORDS
    }
}
