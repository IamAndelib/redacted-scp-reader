package app.redacted.reader.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Folder
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.PaperOut
import app.redacted.reader.model.Article
import app.redacted.reader.model.FileLink
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.fileName
import app.redacted.reader.model.fileNumber
import app.redacted.reader.model.namedFiles

/** After the last word: who wrote it and its license, the folder closing, and where to go from here. */
@Composable
internal fun EndOfFile(
    article: Article,
    onWeb: (url: String) -> Unit,
    onRefer: (slug: String) -> Unit,
    onSite: () -> Unit,
    modifier: Modifier,
) = Column(modifier.padding(top = 16.dp), Arrangement.spacedBy(16.dp)) {
    val objectClass = article.classes.firstOrNull()?.main
    ClosingLine()
    Text(
        stringResource(R.string.end_of_file),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontFamily = FactFont,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
    )
    Provenance(article, onWeb)
    ClosedFolder(article.slug, objectClass)
    if (article.previous != null || article.next != null) Neighbours(article.previous, article.next, onRefer)
    val named = remember(article) { namedFiles(article) }
    if (named.isNotEmpty()) CrossReferences(named, onRefer)
    Button(onSite, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(6.dp)) {
        Text(stringResource(R.string.back_to_site))
    }
}

/** The same plain mark for every file: a class mark here would read as one more thing to tap. */
@Composable
private fun ClosingLine() = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    HorizontalDivider(Modifier.weight(1f), 2.dp)
    Row(Modifier.testTag("end-mark").clearAndSetSemantics {}, Arrangement.spacedBy(7.dp)) {
        repeat(3) { Box(Modifier.size(7.dp).background(MaterialTheme.colorScheme.onSurfaceVariant)) }
    }
    HorizontalDivider(Modifier.weight(1f), 2.dp)
}

/** The paper slips back into its folder, once, when the reader gets here. */
@Composable
private fun ClosedFolder(slug: String, objectClass: ObjectClass?) {
    var closed by rememberSaveable { mutableStateOf(false) }
    val paper = remember { Animatable(if (closed) 0f else 1f) }
    LaunchedEffect(closed) { if (closed) paper.animateTo(0f, tween(CLOSE, easing = Arrive)) }
    Row(
        Modifier.fillMaxWidth().onVisibilityChanged { if (it) closed = true }.padding(top = PaperOut),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        Folder(fileNumber(slug), objectClass) { paper.value }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.file_closed), fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.back_in_archive),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private const val CLOSE = 450

/** The files before and after this one, as the page's own line named them; each card opens its file. */
@Composable
private fun Neighbours(previous: FileLink?, next: FileLink?, onRefer: (slug: String) -> Unit) =
    // As high as each other, whichever name is longer.
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(12.dp)) {
        val half = Modifier.weight(1f).fillMaxHeight()
        if (previous !=
            null
        ) {
            Neighbour(previous, stringResource(R.string.previous_file), Glyphs.BACK, before = true, half, onRefer)
        } else {
            Spacer(half)
        }
        if (next != null) Neighbour(next, stringResource(R.string.next_file), Glyphs.NEXT, before = false, half, onRefer) else Spacer(half)
    }

@Composable
private fun Neighbour(file: FileLink, label: String, arrow: String, before: Boolean, modifier: Modifier, onRefer: (slug: String) -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    val side = if (before) Alignment.Start else Alignment.End
    Column(
        modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainer).clickable(role = Role.Button) { onRefer(file.slug) }
            .heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        Arrangement.spacedBy(2.dp),
        side,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            val glyph = @Composable { Glyph(arrow, null, size = 11.dp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (before) glyph()
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FactFont,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                letterSpacing = 1.sp,
            )
            if (!before) glyph()
        }
        Text(
            file.name,
            fontFamily = FactFont,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = if (before) TextAlign.Start else TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The files this one names, each with a neutral strip before its name. */
@Composable
private fun CrossReferences(slugs: List<String>, onRefer: (slug: String) -> Unit) = Column {
    Text(
        stringResource(R.string.cross_references),
        Modifier.padding(top = 8.dp).semantics { heading() },
        fontSize = 17.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
    )
    Text(
        pluralStringResource(R.plurals.cited, slugs.size, slugs.size),
        Modifier.padding(bottom = 4.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
    slugs.forEachIndexed { index, slug ->
        if (index > 0) HorizontalDivider()
        Row(
            Modifier.fillMaxWidth().rowClick(Role.Button) { onRefer(slug) }.heightIn(min = 52.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            Box(Modifier.size(width = 5.dp, height = 28.dp).background(MaterialTheme.colorScheme.outline, RoundedCornerShape(2.dp)))
            Text(
                fileName(slug),
                Modifier.weight(1f),
                fontFamily = FactFont,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Glyph(Glyphs.NEXT, null, size = 16.dp, color = MaterialTheme.colorScheme.primary)
        }
    }
}
