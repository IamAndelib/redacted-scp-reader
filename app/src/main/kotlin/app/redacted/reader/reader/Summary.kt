package app.redacted.reader.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.archive.LocalStacks
import app.redacted.reader.archive.name
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.OnClassColor
import app.redacted.reader.designsystem.PaperInk
import app.redacted.reader.designsystem.PaperQuiet
import app.redacted.reader.designsystem.PaperWarning
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.StampInk
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.designsystem.fill
import app.redacted.reader.designsystem.paper
import app.redacted.reader.designsystem.symbol
import app.redacted.reader.model.Article
import app.redacted.reader.model.ArticleFlag
import app.redacted.reader.model.Block
import app.redacted.reader.model.ClassLabel
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.beforeLocks
import app.redacted.reader.model.outline
import app.redacted.reader.model.pictures
import app.redacted.reader.model.siteOf
import java.text.DateFormat
import java.util.Date

/** What to know about a file before reading it. Only what its page says: what is missing is left out.
 * [revised] and [copyFrom] are about the copy on the phone: see [ReaderState.Shown] and [ReaderViewModel.copyFrom]. */
@Composable
internal fun Summary(article: Article, revised: Boolean, copyFrom: Long?, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().paper().verticalScroll(rememberScrollState()).padding(18.dp).padding(bottom = 40.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        Column(Modifier.semantics { heading() }) {
            val style = TextStyle(PaperInk, 13.sp, FontWeight.SemiBold, fontFamily = FactFont, letterSpacing = 1.sp)
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.summary), style = style)
                Text(LocalStacks.current.file(article.slug).name, Modifier.weight(1f), textAlign = TextAlign.End, style = style)
            }
            HorizontalDivider(thickness = 2.dp, color = PaperInk)
        }
        article.classes.firstOrNull()?.let { ClassLine(it) }
        article.acs?.let { acs ->
            if (acs.disruption != null || acs.risk != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    acs.disruption?.let { Level(stringResource(R.string.disruption), stringResource(it.title), it.ordinal + 1) }
                    acs.risk?.let { Level(stringResource(R.string.risk), stringResource(it.title), it.ordinal + 1) }
                }
            }
        }
        ContentWarning(article)
        if (revised) {
            DashedLine()
            Text(
                stringResource(R.string.revised),
                style = TextStyle(StampInk, 13.sp, FontWeight.SemiBold, fontFamily = FactFont, lineHeight = 20.sp, letterSpacing = 0.6.sp),
            )
        }
        InThisFile(article)
        DashedLine()
        // Facts, not links: the links are in Document provenance at the end of the file.
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val authors = article.credits.map { it.name }.distinct().joinToString()
            val codeName = LocalStacks.current.file(article.slug).codeName
            if (authors.isNotEmpty()) {
                Labelled(stringResource(R.string.fact_author), authors)
            } else if (codeName != null) {
                Labelled(stringResource(R.string.fact_code_name), codeName)
            }
            Labelled(stringResource(R.string.fact_license), article.license)
            Labelled(stringResource(R.string.fact_source), siteOf(article.sourceUrl) ?: article.sourceUrl)
            copyFrom?.let { Labelled(stringResource(R.string.fact_copy), DateFormat.getDateInstance().format(Date(it))) }
        }
    }
}

/** What the page warns about, to be known before reading. */
@Composable
private fun ContentWarning(article: Article) {
    val adult = ArticleFlag.ADULT in article.flags
    val warning = when {
        article.contentWarnings.isNotEmpty() -> article.contentWarnings.joinToString(" · ")
        ArticleFlag.WARNED in article.flags -> stringResource(R.string.content_warning_inside)
        ArticleFlag.OBSCURES in article.flags -> stringResource(R.string.obscured_pictures)
        else -> null
    }
    if (!adult && warning == null) return
    DashedLine()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val style = TextStyle(PaperWarning, 13.sp, FontWeight.SemiBold, fontFamily = FactFont, lineHeight = 20.sp, letterSpacing = 0.6.sp)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.content_warning), Modifier.weight(1f), style = style)
            if (adult) {
                val spoken = stringResource(R.string.adults_spoken)
                Text(
                    stringResource(R.string.adults),
                    Modifier
                        .border(1.5.dp, PaperWarning, Rounding.Piece)
                        .padding(horizontal = 6.dp)
                        .clearAndSetSemantics { contentDescription = spoken },
                    style = style,
                )
            }
        }
        warning?.let { Fact(it) }
    }
}

@Composable
private fun InThisFile(article: Article) {
    // What stands behind a lock isn't given away here either.
    val known = remember(article) { article.blocks.beforeLocks { false } }
    val sections = remember(known) { outline(known).size }
    val pictures = remember(known) { pictures(known).size }
    val parts = remember(article) { article.blocks.filterIsInstance<Block.Part>() }
    if (sections > 0 || pictures > 0 || parts.isNotEmpty()) {
        DashedLine()
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Quiet(stringResource(R.string.in_this_file))
            if (sections > 0) Fact(pluralStringResource(R.plurals.sections, sections, sections))
            parts.lastOrNull()?.let { Fact(pluralStringResource(R.plurals.parts, it.of, it.of)) }
            parts.firstOrNull { it.missing }?.let { Fact(stringResource(R.string.part_missing_fact, it.number)) }
            if (pictures > 0) Fact(pluralStringResource(R.plurals.pictures, pictures, pictures))
        }
    }
}

@Composable
private fun ClassLine(label: ClassLabel) =
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(52.dp).background(label.main.fill, Rounding.Piece), Alignment.Center) {
            Icon(painterResource(label.main.symbol), null, Modifier.size(30.dp), OnClassColor)
        }
        Column {
            Text(className(label), color = PaperInk, fontSize = TextSize.HEADING, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
            Quiet(stringResource(label.main.about))
        }
    }

/** One of the bar's scales: its name, the meter, and the step it is on. */
@Composable
private fun Level(name: String, value: String, step: Int) = Row(
    Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    Text(name, Modifier.weight(1f), color = PaperInk, fontSize = TextSize.PLAIN, lineHeight = 20.sp)
    Meter(step, PaperInk, Modifier.clearAndSetSemantics {})
    Text(value, Modifier.weight(1f), color = PaperInk, fontSize = TextSize.PLAIN, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Fact(text: String) =
    Text(text, color = PaperInk, fontSize = TextSize.NAME, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold)

/** A label in the archive's type and its value beside it, read out together. */
@Composable
private fun Labelled(label: String, value: String) = Row(
    Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    Arrangement.spacedBy(12.dp),
) {
    Text(
        label,
        Modifier.width(76.dp).alignByBaseline(),
        color = PaperQuiet,
        fontFamily = FactFont,
        fontSize = TextSize.FINE,
        lineHeight = 22.sp,
        letterSpacing = 1.sp,
    )
    Text(value, Modifier.weight(1f).alignByBaseline(), color = PaperInk, fontSize = TextSize.PLAIN, lineHeight = 20.sp)
}

@Composable
private fun Quiet(text: String) = Text(text, color = PaperQuiet, fontSize = TextSize.PLAIN, lineHeight = 22.sp)

@Composable
private fun DashedLine() = Spacer(
    Modifier.fillMaxWidth().height(1.dp).drawBehind {
        val dash = 4.dp.toPx()
        drawLine(
            PaperQuiet,
            Offset(0f, 0f),
            Offset(size.width, 0f),
            1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)),
        )
    },
)

/** The class as the page calls it, when it is one that its author made up. */
@Composable
internal fun className(label: ClassLabel): String = label.label?.trim()?.takeIf { it.isNotEmpty() && label.main == ObjectClass.ESOTERIC }
    ?: stringResource(label.main.title)

@get:StringRes
internal val ObjectClass.title: Int
    get() = when (this) {
        ObjectClass.SAFE -> R.string.class_safe
        ObjectClass.EUCLID -> R.string.class_euclid
        ObjectClass.KETER -> R.string.class_keter
        ObjectClass.THAUMIEL -> R.string.class_thaumiel
        ObjectClass.APOLLYON -> R.string.class_apollyon
        ObjectClass.ARCHON -> R.string.class_archon
        ObjectClass.NEUTRALIZED -> R.string.class_neutralized
        ObjectClass.EXPLAINED -> R.string.class_explained
        ObjectClass.PENDING -> R.string.class_pending
        ObjectClass.ESOTERIC -> R.string.class_esoteric
    }

@get:StringRes
internal val ObjectClass.about: Int
    get() = when (this) {
        ObjectClass.SAFE -> R.string.about_safe
        ObjectClass.EUCLID -> R.string.about_euclid
        ObjectClass.KETER -> R.string.about_keter
        ObjectClass.THAUMIEL -> R.string.about_thaumiel
        ObjectClass.APOLLYON -> R.string.about_apollyon
        ObjectClass.ARCHON -> R.string.about_archon
        ObjectClass.NEUTRALIZED -> R.string.about_neutralized
        ObjectClass.EXPLAINED -> R.string.about_explained
        ObjectClass.PENDING -> R.string.about_pending
        ObjectClass.ESOTERIC -> R.string.about_esoteric
    }
