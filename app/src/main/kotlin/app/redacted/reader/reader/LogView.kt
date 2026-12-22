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
import androidx.compose.ui.platform.testTag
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
import app.redacted.reader.model.LogField
import app.redacted.reader.model.LogLine
import app.redacted.reader.model.Span
import app.redacted.reader.model.mapText
import app.redacted.reader.model.plainText

private val LogText = TextStyle(fontFamily = FactFont, fontSize = 14.sp, lineHeight = 21.sp)
private val LogLabel = TextStyle(fontFamily = FactFont, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)

/**
 * A recording, without line numbers: a plain sheet, its head (title, fields) at the top, BEGIN and END rules, a color
 * for each speaker.
 */
@Composable
internal fun LogView(log: Block.Log, actions: BlockActions, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val speakers = remember(log) { log.lines.filterIsInstance<LogLine.Said>().map { it.speaker }.distinct() }
    val tall = LocalDensity.current.fontScale > 1.3f
    // Nothing in a log is the name of a section.
    CompositionLocalProvider(LocalQuoted provides true) {
        Column(
            modifier.fillMaxWidth().testTag(
                "log",
            ).background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(8.dp)).padding(16.dp),
            Arrangement.spacedBy(12.dp),
        ) {
            log.title?.let {
                Text(it.uppercase(), Modifier.semantics { heading() }, style = LogLabel.copy(letterSpacing = 1.sp), color = accent)
            }
            if (log.fields.isNotEmpty()) {
                Column {
                    log.fields.forEach { field ->
                        // "Interviewer: Dr. Vale" takes Dr. Vale's color, label and name.
                        val who = field.speakerIn(speakers)?.let { speakerColor(it) }
                        val value = @Composable { m: Modifier ->
                            SpanText(
                                field.spans,
                                actions,
                                m,
                                style = LogText.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color =
                                    who ?: Color.Unspecified,
                                ),
                            )
                        }
                        val label = @Composable { m: Modifier ->
                            LogName(field.label, field.written, actions, LogLabel.copy(color = who ?: accent), m)
                        }
                        // Read out as one, unless the label has a link or a footnote of its own to open.
                        val read = if (field.written.isEmpty()) Modifier.semantics(mergeDescendants = true) {} else Modifier
                        if (tall) {
                            Column(Modifier.padding(vertical = 5.dp).then(read)) {
                                label(Modifier)
                                value(Modifier)
                            }
                        } else {
                            Row(Modifier.padding(vertical = 5.dp).then(read), Arrangement.spacedBy(8.dp)) {
                                label(Modifier.width(104.dp))
                                value(Modifier.weight(1f))
                            }
                        }
                        HorizontalDivider(color = accent.copy(alpha = 0.4f))
                    }
                }
            }
            log.lines.forEach { line ->
                when (line) {
                    is LogLine.Marker -> Marker(line, accent, actions)

                    is LogLine.Said -> Said(line, speakerColor(speakers.indexOf(line.speaker)), actions)

                    is LogLine.Action -> SpanText(
                        line.spans,
                        actions,
                        Modifier.padding(start = 17.dp),
                        style = LogText.copy(color = muted, fontStyle = FontStyle.Italic),
                    )
                }
            }
        }
    }
}

/** One speaker's words: the strip in their color down the left, their name above unless they go on. */
@Composable
private fun Said(line: LogLine.Said, color: Color, actions: BlockActions) {
    Column(
        Modifier.fillMaxWidth().drawBehind { drawRect(color, size = Size(5.dp.toPx(), size.height)) }.padding(start = 17.dp),
        Arrangement.spacedBy(2.dp),
    ) {
        // A screen reader hears who speaks with the words; a name with a link or a footnote on its own, to be opened.
        val alone = line.written.isNotEmpty()
        val heard = if (alone) Modifier else Modifier.clearAndSetSemantics {}
        if (!line.continued) LogName(line.speaker, line.written, actions, LogLabel.copy(color = color), heard, capitals = true)
        val aloud = if (line.continued || alone) line.spans else listOf(Span.Text("${line.speaker}: ")) + line.spans
        SpanText(line.spans, actions, style = LogText, aloud = aloud)
    }
}

/** A name in the log: [plain], or as the page has it [written], with its links and footnote numbers. */
@Composable
private fun LogName(
    plain: String,
    written: List<Span>,
    actions: BlockActions,
    style: TextStyle,
    modifier: Modifier = Modifier,
    capitals: Boolean = false,
) {
    val look = { text: String -> if (capitals) text.uppercase() else text }
    if (written.isEmpty()) {
        Text(look(plain), modifier, style = style)
    } else {
        SpanText(remember(written, capitals) { written.mapText(look) }, actions, modifier, style, aloud = written)
    }
}

/** BEGIN LOG and END LOG, in the page's own words, between two dashed rules. */
@Composable
private fun Marker(line: LogLine.Marker, color: Color, actions: BlockActions) =
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        val dashes = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
        val rule = @Composable { m: Modifier ->
            Canvas(m.height(2.dp)) {
                drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), size.height, pathEffect = dashes)
            }
        }
        rule(Modifier.weight(1f))
        val heard = if (line.written.isEmpty()) Modifier.semantics { contentDescription = line.text } else Modifier
        LogName(line.text, line.written, actions, LogLabel.copy(color = color, letterSpacing = 1.sp), heard)
        rule(Modifier.weight(1f))
    }

/**
 * The speaker that a role in the log's head names (Interviewer, Subject…), by a word of their name; null for other
 * fields such as a foreword, and for a role that names no speaker, or several.
 */
internal fun LogField.speakerIn(speakers: List<String>): Int? {
    if (!Role.matches(label.trim().trimEnd(':').trim())) return null
    val named = nameWords(spans.plainText())
    return speakers.indices.filter { nameWords(speakers[it]).any(named::contains) }.singleOrNull()
}

private val Role = Regex("(?i)(interviewer|interviewee|interviewed|subject|participants?|researcher|speaker|respondent)s?")

/** The words of a name that tell people apart: not titles, not "SCP". */
private fun nameWords(text: String) = text.uppercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 3 && it !in Titles }.toSet()

private val Titles =
    setOf("SCP", "THE", "AND", "DOCTOR", "AGENT", "RESEARCHER", "JUNIOR", "SENIOR", "DIRECTOR", "SITE", "CLASS", "PROFESSOR", "OFFICER")
