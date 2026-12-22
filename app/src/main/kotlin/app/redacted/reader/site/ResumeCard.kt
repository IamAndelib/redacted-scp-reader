package app.redacted.reader.site

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.afterTouch
import app.redacted.reader.archive.Detail
import app.redacted.reader.archive.StackFile
import app.redacted.reader.archive.name
import app.redacted.reader.data.LogEntry
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.classFill
import app.redacted.reader.record.howFar

private val StripWidth = 8.dp

/** The file to go on with. The strip at its side fills with the class's color as it is read. */
@Composable
internal fun ResumeCard(file: StackFile, entry: LogEntry, modifier: Modifier = Modifier, onResume: () -> Unit) {
    val progress = entry.progress ?: return
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(colors.surfaceContainer)
            .strip(progress.percent / 100f, classFill(file.objectClass), colors.outlineVariant)
            .clickable(role = Role.Button, onClick = afterTouch(onResume))
            .heightIn(min = 92.dp).padding(start = StripWidth + 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            Detail(stringResource(R.string.resume_file))
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(file.name) }
                    if (file.number != null && file.title.isNotEmpty()) append(" ${file.title}")
                },
                fontSize = 16.sp,
                lineHeight = 22.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Detail(listOfNotNull(progress.section, howFar(progress)).joinToString(" · "))
        }
        Glyph(Glyphs.NEXT, null, size = 18.dp, color = colors.primary)
    }
}

private fun Modifier.strip(share: Float, read: Color, left: Color) = drawBehind {
    val width = StripWidth.toPx()
    val start = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f, 0f)
    drawRect(left, start, Size(width, size.height))
    drawRect(read, start, Size(width, size.height * share))
}
