package app.redacted.reader.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.speakerColor
import app.redacted.reader.model.Block
import app.redacted.reader.model.LogLine
import app.redacted.reader.model.Span

private val LogText = TextStyle(fontFamily = FactFont, fontSize = 14.sp, lineHeight = 21.sp)
private val LogLabel = TextStyle(fontFamily = FactFont, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)

/** A recording as round 4 drew it: a plain sheet, its fields, BEGIN and END rules, numbered lines, a color for each speaker. */
@Composable
internal fun LogView(log: Block.Log, actions: BlockActions, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val speakers = remember(log) { log.lines.filterIsInstance<LogLine.Said>().map { it.speaker }.distinct() }
    val tall = LocalDensity.current.fontScale > 1.3f
    // Nothing in a log is the name of a section.
    CompositionLocalProvider(LocalQuoted provides true) {
        Column(
            modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(8.dp)).padding(16.dp),
            Arrangement.spacedBy(12.dp),
        ) {
            log.title?.let {
                Text(it.uppercase(), Modifier.semantics { heading() }, style = LogLabel.copy(letterSpacing = 1.sp), color = accent)
            }
            if (log.fields.isNotEmpty()) {
                Column {
                    log.fields.forEach { field ->
                        val value = @Composable { m: Modifier -> SpanText(field.spans, actions, m, style = LogText.copy(fontSize = 13.sp, lineHeight = 19.sp)) }
                        val label = @Composable { m: Modifier -> Text(field.label, m, style = LogLabel, color = accent) }
                        if (tall) {
                            Column(Modifier.padding(vertical = 5.dp).semantics(mergeDescendants = true) {}) { label(Modifier); value(Modifier) }
                        } else {
                            Row(Modifier.padding(vertical = 5.dp).semantics(mergeDescendants = true) {}, Arrangement.spacedBy(8.dp)) {
                                label(Modifier.width(104.dp))
                                value(Modifier.weight(1f))
                            }
                        }
                        HorizontalDivider(color = accent.copy(alpha = 0.4f))
                    }
                }
            }
            var number = 0
            log.lines.forEach { line ->
                when (line) {
                    is LogLine.Marker -> Marker(line.text, accent)
                    is LogLine.Said -> Numbered(++number, muted) { Said(line, speakerColor(speakers.indexOf(line.speaker)), actions) }
                    is LogLine.Action -> Numbered(++number, muted) {
                        SpanText(line.spans, actions, Modifier.padding(start = 17.dp), style = LogText.copy(color = muted, fontStyle = FontStyle.Italic))
                    }
                }
            }
        }
    }
}

/** A line's number in the margin, as on a transcript. */
@Composable
private fun Numbered(number: Int, color: Color, content: @Composable () -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        Text("%02d".format(number), Modifier.widthIn(min = 24.dp).padding(top = 2.dp), style = LogText.copy(fontSize = 12.sp), color = color, softWrap = false)
        Column(Modifier.weight(1f)) { content() }
    }

/** One speaker's words: the strip in their color down the left, their name above unless they go on. */
@Composable
private fun Said(line: LogLine.Said, color: Color, actions: BlockActions) {
    Column(
        Modifier.fillMaxWidth().drawBehind { drawRect(color, size = Size(5.dp.toPx(), size.height)) }.padding(start = 17.dp),
        Arrangement.spacedBy(2.dp),
    ) {
        if (!line.continued) Text(line.speaker.uppercase(), Modifier.clearAndSetSemantics {}, style = LogLabel, color = color)
        // A screen reader hears who speaks with the words.
        val aloud = if (line.continued) line.spans else listOf(Span.Text("${line.speaker}: ")) + line.spans
        SpanText(line.spans, actions, style = LogText, aloud = aloud)
    }
}

/** BEGIN LOG and END LOG, in the page's own words, between two dashed rules. */
@Composable
private fun Marker(text: String, color: Color) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
    val dashes = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
    val rule = @Composable { m: Modifier ->
        Canvas(m.height(2.dp)) { drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), size.height, pathEffect = dashes) }
    }
    rule(Modifier.weight(1f))
    Text(text, Modifier.semantics { contentDescription = text }, style = LogLabel.copy(letterSpacing = 1.sp), color = color)
    rule(Modifier.weight(1f))
}
