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
import app.redacted.reader.model.linkTarget

private val Underlined = SpanStyle(textDecoration = TextDecoration.Underline)

private val Bars = Regex("\u2588+")

/**
 * The text as Compose draws it. Runs of █ are black bars on paper: they get the style [redaction], also inside a link.
 * [onLink] gets the target of a tapped link.
 */
fun List<Span>.toAnnotatedString(
    linkStyle: SpanStyle = Underlined,
    redaction: SpanStyle = SpanStyle(),
    onLink: (LinkTarget) -> Unit,
): AnnotatedString = buildAnnotatedString { add(this@toAnnotatedString, linkStyle, redaction, onLink) }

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

private fun AnnotatedString.Builder.add(
    spans: List<Span>,
    linkStyle: SpanStyle,
    redaction: SpanStyle,
    onLink: (LinkTarget) -> Unit,
) {
    fun styled(style: SpanStyle, inner: List<Span>) = withStyle(style) { add(inner, linkStyle, redaction, onLink) }
    spans.forEach { span ->
        when (span) {
            is Span.Text -> addText(span.text, redaction)
            is Span.Bold -> styled(SpanStyle(fontWeight = FontWeight.Bold), span.spans)
            is Span.Italic -> styled(SpanStyle(fontStyle = FontStyle.Italic), span.spans)
            is Span.Strike -> styled(SpanStyle(textDecoration = TextDecoration.LineThrough), span.spans)
            is Span.Underline -> styled(Underlined, span.spans)
            is Span.FootnoteRef -> withStyle(SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = 0.7.em)) {
                append(span.number.toString())
            }
            is Span.Link -> when (val target = linkTarget(span.href)) {
                LinkTarget.None -> add(span.spans, linkStyle, redaction, onLink)
                else -> withLink(LinkAnnotation.Clickable(span.href, TextLinkStyles(linkStyle)) { onLink(target) }) {
                    add(span.spans, linkStyle, redaction, onLink)
                }
            }
            Span.LineBreak -> append("\n")
            Span.Unsupported -> Unit
        }
    }
}
