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
 */
fun List<Span>.toAnnotatedString(
    linkStyle: SpanStyle = Underlined,
    redaction: SpanStyle = SpanStyle(),
    onFootnote: ((number: Int, words: String) -> Unit)? = null,
    footnote: (Int) -> String = Int::toString,
    touch: LinkTouch? = null,
    onLink: (LinkTarget) -> Unit,
): AnnotatedString = buildAnnotatedString { add(this@toAnnotatedString, Looks(linkStyle, redaction, onFootnote, footnote, touch), onLink) }

private class Looks(
    val link: SpanStyle,
    val redaction: SpanStyle,
    val onFootnote: ((Int, String) -> Unit)?,
    val footnote: (Int) -> String,
    val touch: LinkTouch?,
) {
    private var links = 0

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

/** Whether a footnote's number is somewhere in the text. */
internal fun List<Span>.hasFootnote(): Boolean = any {
    when (it) {
        is Span.FootnoteRef -> true
        is Span.Bold -> it.spans.hasFootnote()
        is Span.Italic -> it.spans.hasFootnote()
        is Span.Strike -> it.spans.hasFootnote()
        is Span.Underline -> it.spans.hasFootnote()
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

            is Span.Link -> when (val target = linkTarget(span.href)) {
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
