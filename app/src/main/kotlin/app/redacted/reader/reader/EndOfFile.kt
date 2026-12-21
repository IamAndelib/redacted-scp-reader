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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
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
import app.redacted.reader.model.CreditRole
import app.redacted.reader.model.FileLink
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.PictureCredit
import app.redacted.reader.model.fileName
import app.redacted.reader.model.fileNumber
import app.redacted.reader.model.linkTarget
import app.redacted.reader.model.namedFiles
import app.redacted.reader.model.siteOf

/** So many picture credits stand open. More would push everything else away. */
private const val FEW = 3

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

/** Who wrote it, where it comes from and its license: showing them is a condition of using the text. */
@Composable
private fun Provenance(article: Article, onWeb: (url: String) -> Unit) = Column(
    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(8.dp))
        .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 8.dp),
) {
    Text(
        stringResource(R.string.provenance),
        Modifier.semantics { heading() },
        fontSize = 17.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
    )
    Text(article.title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    HorizontalDivider(Modifier.padding(top = 12.dp, bottom = 4.dp))
    if (article.credits.isEmpty()) UnnamedAuthor()
    article.credits.groupBy { it.role }.forEach { (role, credits) ->
        val label = when (role) {
            CreditRole.AUTHOR -> pluralStringResource(R.plurals.by_author, credits.size)
            CreditRole.REWRITE -> stringResource(R.string.by_rewrite)
            CreditRole.TRANSLATOR -> stringResource(R.string.by_translation)
            CreditRole.MAINTAINER, CreditRole.SUBMITTER -> stringResource(R.string.by_keeper)
        }
        Fact(label) { Text(credits.joinToString { it.name }, style = MaterialTheme.typography.bodyMedium) }
    }
    Fact(stringResource(R.string.license_label), together = false) {
        TextAction(article.license, { onWeb(licenseUrl(article.license)) }, inLine = true)
    }
    Fact(stringResource(R.string.source_label), together = false) {
        TextAction(article.sourceUrl.substringAfter("://"), { onWeb(article.sourceUrl) }, inLine = true)
    }
    if (article.pictureCredits.isNotEmpty()) {
        Fact(stringResource(R.string.images_label), together = false) {
            PictureCredits(article.pictureCredits, onWeb)
        }
    }
}

/** One line of the provenance: its label in a column at the left, the value beside it; with large text, above it. */
@Composable
private fun Fact(label: String, together: Boolean = true, value: @Composable () -> Unit) {
    val modifier = Modifier.fillMaxWidth()
        .then(if (together) Modifier.semantics(mergeDescendants = true) {} else Modifier)
        .heightIn(min = 48.dp)
        .padding(vertical = 12.dp)
    val labelText = @Composable { width: Modifier ->
        Text(label, width, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
    if (LocalDensity.current.fontScale > LARGE_TEXT) {
        Column(modifier, Arrangement.spacedBy(4.dp)) {
            labelText(Modifier)
            value()
        }
    } else {
        // On one line by their words: a value that is a link is a finger high, its words centred in it.
        Row(modifier, Arrangement.spacedBy(12.dp)) {
            labelText(Modifier.width(LabelWidth).alignByBaseline())
            Box(Modifier.weight(1f).alignByBaseline()) { value() }
        }
    }
}

/** Above this text size the labels no longer fit beside the values. */
private const val LARGE_TEXT = 1.3f

private val LabelWidth = 84.dp

@Composable
private fun Link(text: String, onClick: () -> Unit) = TextAction(text, onClick, inLine = true)

@Composable
private fun PictureCredits(credits: List<PictureCredit>, onWeb: (url: String) -> Unit) = Column {
    var open by rememberSaveable { mutableStateOf(credits.size <= FEW) }
    if (!open) return@Column Link(pluralStringResource(R.plurals.picture_credits_folded, credits.size, credits.size)) { open = true }
    credits.forEach { credit ->
        // Without a name only the file tells which picture is meant.
        val line = creditLine(credit).let { if (credit.author == null) stringResource(R.string.of_picture, credit.fileName, it) else it }
        val source = credit.sourceUrl?.let(::linkTarget)
        when {
            source is LinkTarget.Web && siteOf(credit.sourceUrl) != null -> Link(line) { onWeb(source.url) }
            else -> Text(line, Modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** A redacted name and WITHHELD, in the archive's voice; a screen reader hears in plain words that the page names nobody. */
@Composable
private fun UnnamedAuthor() = Fact(pluralStringResource(R.plurals.by_author, 1)) {
    val said = stringResource(R.string.no_author_said)
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = said
        },
        Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 72.dp, height = 16.dp).background(MaterialTheme.colorScheme.onSurface))
        Text(
            stringResource(R.string.no_author),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontFamily = FactFont,
            fontSize = 13.sp,
            letterSpacing = 1.sp,
        )
    }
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

/** The files this one names, each with a strip in its class color once the archive knows it (until then, neutral). */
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

/** `CC BY-SA 3.0` is explained at `…/licenses/by-sa/3.0/`. */
private fun licenseUrl(license: String): String {
    val (kind, version) = license.removePrefix("CC ").lowercase().split(" ")
    return "https://creativecommons.org/licenses/$kind/$version/"
}
