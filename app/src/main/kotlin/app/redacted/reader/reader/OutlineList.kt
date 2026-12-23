package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.designsystem.isLargeText
import app.redacted.reader.model.Section

/** How long each section of a long file takes, and how long is [left] in the whole file. */
internal data class SectionTimes(val minutes: List<Int>, val left: Int)

/** The sections of the file: read, here, still to come. A long file's list opens at the reader's section and says how long each takes. */
@Composable
internal fun ColumnScope.Outline(sections: List<Section>, current: Section?, times: SectionTimes?, onJump: (Section) -> Unit) {
    if (sections.isEmpty()) {
        Stamp(stringResource(R.string.no_sections), MaterialTheme.colorScheme.error, Modifier.padding(vertical = 12.dp), small = true)
    }
    val here = sections.indexOf(current)
    // Beside a time in large letters, a name would break in the middle of a word.
    val isLarge = isLargeText()
    val atHere = remember { BringIntoViewRequester() }
    if (times != null) {
        val count = pluralStringResource(R.plurals.sections, sections.size, sections.size)
        Aside(count + " · " + stringResource(R.string.minutes_left, readingTime(times.left)), Modifier.padding(bottom = 4.dp))
        LaunchedEffect(Unit) {
            // The rows have no places before the first frame.
            withFrameNanos {}
            atHere.bringIntoView()
        }
    }
    sections.forEachIndexed { index, section ->
        val said = when {
            index < here -> stringResource(R.string.section_read)
            index == here -> stringResource(R.string.you_are_here)
            else -> null
        }
        Row(
            (if (index == here) Modifier.bringIntoViewRequester(atHere) else Modifier)
                .fillMaxWidth().rowClick { onJump(section) }
                // Where the row shows its minutes, only the mark in front says that the reader is here.
                .semantics { if (said != null && (index < here || times != null)) stateDescription = said }
                .heightIn(min = 50.dp),
            Arrangement.spacedBy(14.dp),
            Alignment.CenterVertically,
        ) {
            Mark(index.compareTo(here))
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(
                    section.title,
                    Modifier.spokenAs(section.title),
                    fontSize = TextSize.NAME,
                    lineHeight = 22.sp,
                    fontWeight = if (index == here) FontWeight.Bold else FontWeight.Normal,
                )
                if (times != null && isLarge) Aside(readingTime(times.minutes[index]))
            }
            if (times != null) {
                if (!isLarge) Aside(readingTime(times.minutes[index]))
            } else if (index == here) {
                Aside(stringResource(R.string.you_are_here))
            }
        }
    }
}

/** Below 0 for a section that was read, 0 for the reader's, above 0 for one still to come. */
@Composable
private fun Mark(order: Int) = Box(Modifier.size(18.dp), Alignment.Center) {
    val colors = MaterialTheme.colorScheme
    when {
        order < 0 -> Glyph(Glyphs.CHECK, null, size = 18.dp, color = colors.onSurfaceVariant)
        order == 0 -> Box(Modifier.size(10.dp).background(colors.primary, CircleShape))
        else -> Box(Modifier.size(10.dp).border(2.dp, colors.outline, CircleShape))
    }
}

@Composable
private fun Aside(text: String, modifier: Modifier = Modifier) = Text(
    text,
    modifier,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontFamily = FactFont,
    fontSize = TextSize.FINE,
    lineHeight = 16.sp,
)
