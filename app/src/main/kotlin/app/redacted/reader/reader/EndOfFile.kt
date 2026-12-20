package app.redacted.reader.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Folder
import app.redacted.reader.designsystem.PaperOut
import app.redacted.reader.designsystem.symbol
import app.redacted.reader.model.Article
import app.redacted.reader.model.CreditRole
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.PictureCredit
import app.redacted.reader.model.fileName
import app.redacted.reader.model.fileNumber
import app.redacted.reader.model.linkTarget
import app.redacted.reader.model.namedFiles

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
    ClosingLine(objectClass)
    Text(
        stringResource(R.string.end_of_file),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontFamily = FactFont,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
    )
    Source(article, onWeb)
    ClosedFolder(article.slug, objectClass)
    val named = remember(article) { namedFiles(article) }
    if (named.isNotEmpty()) NamedFiles(named, onRefer)
    Button(onSite, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(6.dp)) {
        Text(stringResource(R.string.back_to_site))
    }
}

@Composable
private fun ClosingLine(objectClass: ObjectClass?) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    HorizontalDivider(Modifier.weight(1f), 2.dp)
    if (objectClass != null) {
        Icon(painterResource(objectClass.symbol), null, Modifier.size(20.dp), MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider(Modifier.weight(1f), 2.dp)
    }
}

/** Who wrote it, where it comes from and its license: showing them is a condition of using the text. */
@Composable
private fun Source(article: Article, onWeb: (url: String) -> Unit) = Column(
    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(8.dp)).padding(16.dp),
) {
    Text(article.title, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
    if (article.credits.isEmpty()) UnnamedAuthor()
    article.credits.groupBy { it.role }.forEach { (role, credits) ->
        val label = when (role) {
            CreditRole.AUTHOR -> R.string.written_by
            CreditRole.REWRITE -> R.string.rewritten_by
            CreditRole.TRANSLATOR -> R.string.translated_by
            CreditRole.MAINTAINER, CreditRole.SUBMITTER -> R.string.kept_by
        }
        Text(stringResource(label, credits.joinToString { it.name }), style = MaterialTheme.typography.bodyMedium)
    }
    Link(stringResource(R.string.license, article.license)) { onWeb(licenseUrl(article.license)) }
    Link(article.sourceUrl.substringAfter("://")) { onWeb(article.sourceUrl) }
    if (article.pictureCredits.isNotEmpty()) PictureCredits(article.pictureCredits, onWeb)
}

@Composable
private fun Link(text: String, onClick: () -> Unit) = Box(
    Modifier.clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp),
    Alignment.CenterStart,
) {
    Text(text, color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun PictureCredits(credits: List<PictureCredit>, onWeb: (url: String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(credits.size <= FEW) }
    if (!open) return Link(stringResource(R.string.picture_credits_folded, credits.size)) { open = true }
    Text(
        stringResource(R.string.picture_credits),
        Modifier.padding(top = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
    )
    credits.forEach { credit ->
        // Without a name only the file tells which picture is meant.
        val line = creditLine(credit).let { if (credit.author == null) stringResource(R.string.of_picture, credit.fileName, it) else it }
        val source = credit.sourceUrl?.let(::linkTarget)
        when {
            source is LinkTarget.Web && credit.sourceHost() != null -> Link(line) { onWeb(source.url) }
            else -> Text(line, Modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** A redacted name, and in plain words why: it must never look as if the app hid it. */
@Composable
private fun UnnamedAuthor() {
    Row(
        Modifier.clearAndSetSemantics {},
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.written_by, "").trim(), style = MaterialTheme.typography.bodyMedium)
        Box(Modifier.size(width = 112.dp, height = 16.dp).background(MaterialTheme.colorScheme.onSurface))
    }
    Text(
        stringResource(R.string.no_author),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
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
            Text(stringResource(R.string.back_in_archive), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private const val CLOSE = 450

@Composable
private fun NamedFiles(slugs: List<String>, onRefer: (slug: String) -> Unit) = Column {
    Text(
        stringResource(R.string.named_files),
        Modifier.padding(top = 8.dp, bottom = 4.dp).semantics { heading() },
        fontSize = 17.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
    )
    slugs.forEachIndexed { index, slug ->
        if (index > 0) HorizontalDivider()
        Box(Modifier.fillMaxWidth().clickable(role = Role.Button) { onRefer(slug) }.heightIn(min = 52.dp), Alignment.CenterStart) {
            Text(fileName(slug), fontFamily = FactFont, fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** `CC BY-SA 3.0` is explained at `…/licenses/by-sa/3.0/`. */
private fun licenseUrl(license: String): String {
    val (kind, version) = license.removePrefix("CC ").lowercase().split(" ")
    return "https://creativecommons.org/licenses/$kind/$version/"
}
