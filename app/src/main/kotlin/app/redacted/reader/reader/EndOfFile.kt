package app.redacted.reader.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.LocalHome
import app.redacted.reader.R
import app.redacted.reader.archive.LocalStacks
import app.redacted.reader.archive.Slot
import app.redacted.reader.archive.StackFile
import app.redacted.reader.archive.calledToo
import app.redacted.reader.archive.mark
import app.redacted.reader.archive.name
import app.redacted.reader.archive.said
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Folder
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.PaperOut
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.designsystem.classInk
import app.redacted.reader.designsystem.paperOnPage
import app.redacted.reader.model.Article
import app.redacted.reader.model.FileLink
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.fileName
import app.redacted.reader.model.fileNumber
import app.redacted.reader.model.namedFiles
import app.redacted.reader.model.slugOf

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
        fontSize = TextSize.FINE,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
    )
    Provenance(article, onWeb)
    ClosedFolder(article.slug, objectClass)
    WayOn(article, onRefer, onSite)
    val named = remember(article) { namedFiles(article) }
    if (named.isNotEmpty()) CrossReferences(named, onRefer)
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
        Folder(LocalStacks.current.file(slug).mark, objectClass) { paper.value }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.file_closed), fontSize = TextSize.STORY, lineHeight = 25.sp, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.back_in_archive),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private const val CLOSE = 450

/**
 * One line to the file before, to the tab the reader came from and to the file after. The page's own line names them;
 * without one the archive's list does. A name without a number would not fit, so only a screen reader says it.
 */
@Composable
private fun WayOn(article: Article, onRefer: (slug: String) -> Unit, onSite: () -> Unit) = Column {
    val stacks = LocalStacks.current
    val number = stacks.file(article.slug).number
    fun near(step: Int) = number?.let { stacks.near(it, step) }?.let { FileLink(it.slug, fileName(slugOf(it.number ?: number))) }
    val home = stringResource(LocalHome.current)
    val back = stringResource(R.string.back_to, home)
    HorizontalDivider()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { (article.previous ?: near(-1))?.let { Neighbor(it, before = true, onRefer) } }
        TextAction(
            home,
            onSite,
            Modifier.semantics { contentDescription = back },
            color = paperOnPage(),
            style = LocalTextStyle.current.copy(fontSize = noLargerThan(TextSize.STORY, 28.dp), fontWeight = FontWeight.Bold),
        )
        Box(Modifier.weight(1f), Alignment.CenterEnd) { (article.next ?: near(1))?.let { Neighbor(it, before = false, onRefer) } }
    }
    HorizontalDivider()
}

@Composable
private fun Neighbor(file: FileLink, before: Boolean, onRefer: (slug: String) -> Unit) {
    val number = fileNumber(file.slug)
    val said = stringResource(if (before) R.string.previous_said else R.string.next_said, file.name)
    TextAction(
        number ?: stringResource(if (before) R.string.previous else R.string.next),
        { onRefer(file.slug) },
        Modifier.semantics { contentDescription = said },
        glyph = Glyphs.BACK.takeIf { before },
        glyphAfter = Glyphs.NEXT.takeIf { !before },
        style = LocalTextStyle.current.copy(
            fontFamily = FactFont,
            fontSize = noLargerThan(
                TextSize.NAME,
                if (number !=
                    null
                ) {
                    24.dp
                } else {
                    18.dp
                },
            ),
        ),
    )
}

/** The three share one line, whatever the text size. */
@Composable
private fun noLargerThan(size: TextUnit, most: Dp): TextUnit = with(LocalDensity.current) { minOf(size.toPx(), most.toPx()).toSp() }

/** The files this one names, each with a strip in its class color, its number and its title. */
@Composable
private fun CrossReferences(slugs: List<String>, onRefer: (slug: String) -> Unit) = Column {
    Text(
        stringResource(R.string.cross_references),
        Modifier.padding(top = 8.dp).semantics { heading() },
        fontSize = TextSize.STORY,
        lineHeight = 25.sp,
        fontWeight = FontWeight.Bold,
    )
    Text(
        pluralStringResource(R.plurals.cited, slugs.size, slugs.size),
        Modifier.padding(bottom = 4.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
    val stacks = LocalStacks.current
    slugs.forEachIndexed { index, slug ->
        if (index > 0) HorizontalDivider()
        CitedFile(stacks.file(slug), onRefer)
    }
}

@Composable
private fun CitedFile(file: StackFile, onRefer: (slug: String) -> Unit) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val words = said(file)
    Row(
        Modifier.fillMaxWidth().then(if (file.written) Modifier.rowClick(Role.Button) { onRefer(file.slug) } else Modifier)
            .clearAndSetSemantics { contentDescription = words }.heightIn(min = 52.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        val strip = Modifier.size(width = 5.dp, height = 28.dp)
        if (file.written) Box(strip.background(classInk(file.objectClass), Rounding.Piece)) else Slot("", strip)
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(
                file.name,
                color = if (file.written) MaterialTheme.colorScheme.onSurface else quiet,
                fontFamily = FactFont,
                fontSize = TextSize.NAME,
                lineHeight = 23.sp,
                fontWeight = FontWeight.SemiBold,
            )
            val title = if (file.written) file.calledToo.orEmpty() else stringResource(R.string.unassigned)
            if (title.isNotEmpty()) Text(title, color = quiet, fontSize = TextSize.PLAIN, lineHeight = 19.sp)
        }
        if (file.written) Glyph(Glyphs.NEXT, null, size = 16.dp, color = MaterialTheme.colorScheme.primary)
    }
}
