package app.redacted.reader.reader

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withAnnotation
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.Span
import app.redacted.reader.model.footnoteWords
import app.redacted.reader.model.linkTarget

private val Underlined = SpanStyle(textDecoration = TextDecoration.Underline)

private val Bars = Regex("\u2588+")

/** How links answer a touch: [lit] is their look then, [tapped] the one that was tapped just now, and [onTap] gets its number. */
class LinkTouch(val lit: SpanStyle, val tapped: Int?, val onTap: (Int) -> Unit)

/**
 * The text as Compose draws it. Runs of █ are black bars on paper: they get the style [redaction], also inside a link.
 * [onLink] gets the target of a tapped link. A footnote's number is a link too when there is [onFootnote], which gets
 * the number and the words before it; [footnote] is what stands for the number. With [touch], a touched link lights up.
 * Words that others take the place of are drawn as [swaps] says. A link to a mark on the page is one only if it [leads] there.
 */
fun List<Span>.toAnnotatedString(
    linkStyle: SpanStyle = Underlined,
    redaction: SpanStyle = SpanStyle(),
    onFootnote: ((number: Int, words: String) -> Unit)? = null,
    footnote: (Int) -> String = Int::toString,
    touch: LinkTouch? = null,
    swaps: Swaps = Swaps(),
    leads: (mark: String) -> Boolean = { true },
    onLink: (LinkTarget) -> Unit,
): AnnotatedString = buildAnnotatedString {
    add(this@toAnnotatedString, Looks(linkStyle, redaction, onFootnote, footnote, touch, swaps, leads), onLink)
}

private class Looks(
    val link: SpanStyle,
    val redaction: SpanStyle,
    val onFootnote: ((Int, String) -> Unit)?,
    val footnote: (Int) -> String,
    val touch: LinkTouch?,
    val swaps: Swaps,
    val leads: (mark: String) -> Boolean,
) {
    private var links = 0
    private var swapped = 0

    /** Among words that swap at a tap, where a link of theirs can't be followed. */
    var inSwap = false

    /** On either side of a swap, tapped as a whole or not: only the outermost ones are counted. */
    var withinSwap = false

    fun nextSwap(): Int = swapped++

    /** Where [link] leads from here. */
    fun target(link: Span.Link): LinkTarget {
        val target = linkTarget(link.href)
        return if (inSwap || (target is LinkTarget.Mark && !leads(target.name))) LinkTarget.None else target
    }

    /** The next link of the text, a footnote's number too, in the look of [style]. */
    fun link(tag: String, style: SpanStyle, onClick: () -> Unit): LinkAnnotation {
        val number = links++
        val lit = touch?.let { style.merge(it.lit) }
        return LinkAnnotation.Clickable(tag, TextLinkStyles(lit?.takeIf { touch.tapped == number } ?: style, pressedStyle = lit)) {
            touch?.onTap(number)
            onClick()
        }
    }
}

/** The side that shows now, to be tapped for the other. Once swapped, both show when one holds a link: that one is followed, the other taps back. */
private fun AnnotatedString.Builder.addSwap(swap: Span.Swap, looks: Looks, onLink: (LinkTarget) -> Unit) {
    // One inside another has nothing of its own to tap: it shows both its sides.
    if (looks.withinSwap) return add(swap.shown + Span.Text(" ") + swap.under, looks, onLink)
    val number = looks.nextSwap()
    val swapped = number in looks.swaps.swapped
    val color = looks.link.color
    val style = if (swapped) looks.link.copy(background = color.copy(alpha = 0.16f)) else SpanStyle(color)
    fun side(spans: List<Span>) = withLink(looks.link("swap:$number", style) { looks.swaps.onSwap(number) }) {
        looks.inSwap = true
        add(spans, looks, onLink)
        looks.inSwap = false
    }
    looks.withinSwap = true
    when {
        !swapped -> withAnnotation(DOTTED, "") { side(swap.shown) }

        swap.under.hasLink() -> {
            side(swap.shown)
            add(listOf(Span.Text(" ")) + swap.under, looks, onLink)
        }

        swap.shown.hasLink() -> {
            add(swap.shown + Span.Text(" "), looks, onLink)
            side(swap.under)
        }

        else -> side(swap.under)
    }
    looks.withinSwap = false
}

/** Whether a footnote's number is somewhere in the text. */
internal fun List<Span>.hasFootnote(): Boolean = any {
    when (it) {
        is Span.FootnoteRef -> true
        is Span.Bold -> it.spans.hasFootnote()
        is Span.Italic -> it.spans.hasFootnote()
        is Span.Strike -> it.spans.hasFootnote()
        is Span.Underline -> it.spans.hasFootnote()
        is Span.Swap -> (it.shown + it.under).hasFootnote()
        is Span.Link -> it.spans.hasFootnote()
        else -> false
    }
}

/** What a screen reader says: "redacted" once, not the name of every block. */
fun spoken(text: String, redacted: String = "redacted"): String = text.replace(Bars, redacted)

internal fun hasBars(text: String) = Bars.containsMatchIn(text)

private fun AnnotatedString.Builder.addText(text: String, redaction: SpanStyle) {
    var done = 0
    Bars.findAll(text).forEach { bar ->
        append(text.substring(done, bar.range.first))
        withStyle(redaction) { append(bar.value) }
        done = bar.range.last + 1
    }
    append(text.substring(done))
}

private fun AnnotatedString.Builder.add(spans: List<Span>, looks: Looks, onLink: (LinkTarget) -> Unit) {
    val redaction = looks.redaction
    fun styled(style: SpanStyle, inner: List<Span>) = withStyle(style) { add(inner, looks, onLink) }
    spans.forEach { span ->
        when (span) {
            is Span.Text -> addText(span.text, redaction)

            is Span.Bold -> styled(SpanStyle(fontWeight = FontWeight.Bold), span.spans)

            is Span.Italic -> styled(SpanStyle(fontStyle = FontStyle.Italic), span.spans)

            is Span.Strike -> styled(SpanStyle(textDecoration = TextDecoration.LineThrough), span.spans)

            is Span.Underline -> styled(Underlined, span.spans)

            is Span.FootnoteRef -> {
                val number = {
                    withStyle(SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = 0.7.em)) {
                        append(looks.footnote(span.number))
                    }
                }
                val tapped = looks.onFootnote
                if (tapped == null) {
                    number()
                } else {
                    val words = footnoteWords(toAnnotatedString().text)
                    withLink(
                        looks.link("footnote:${span.number}", SpanStyle(looks.link.color)) {
                            tapped(span.number, words)
                        },
                    ) { number() }
                }
            }

            is Span.Swap -> addSwap(span, looks, onLink)

            is Span.Link -> when (val target = looks.target(span)) {
                LinkTarget.None -> add(span.spans, looks, onLink)

                else -> withLink(looks.link(span.href, looks.link) { onLink(target) }) {
                    add(span.spans, looks, onLink)
                }
            }

            Span.LineBreak -> append("\n")

            Span.Unsupported -> Unit
        }
    }
}
