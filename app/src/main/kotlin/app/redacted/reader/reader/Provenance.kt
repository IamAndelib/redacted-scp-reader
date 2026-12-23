package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.archive.LocalStacks
import app.redacted.reader.archive.calledToo
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.model.Article
import app.redacted.reader.model.CreditRole
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.PictureCredit
import app.redacted.reader.model.fileName
import app.redacted.reader.model.linkTarget
import app.redacted.reader.model.siteOf

/** So many picture credits stand open. More would push everything else away. */
private const val FEW = 3

/** Who wrote it, where it comes from and its license: showing them is a condition of using the text. */
@Composable
internal fun Provenance(article: Article, onWeb: (url: String) -> Unit) = Column(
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
    val called = LocalStacks.current.file(article.slug).calledToo
    Text(
        listOfNotNull(article.title, called).joinToString(" · "),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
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

/** `CC BY-SA 3.0` is explained at `…/licenses/by-sa/3.0/`. */
private fun licenseUrl(license: String): String {
    val (kind, version) = license.removePrefix("CC ").lowercase().split(" ")
    return "https://creativecommons.org/licenses/$kind/$version/"
}
