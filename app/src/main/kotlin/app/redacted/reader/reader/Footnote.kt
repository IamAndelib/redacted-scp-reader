package app.redacted.reader.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.BookFont
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.model.Block
import app.redacted.reader.model.Footnote
import app.redacted.reader.model.Span
import app.redacted.reader.model.foldContents
import kotlinx.coroutines.launch

/** In the place of a note whose part of the page is still locked. */
private val Redacted = listOf(Span.Text("█".repeat(16)))

/** The notes where the page has them, usually at its end, so none is only behind a tap. */
@Composable
internal fun FootnoteList(block: Block.Footnotes, actions: BlockActions, modifier: Modifier = Modifier) {
    // A fold of the same family, closed at first: each note also opens on its own from its number.
    val folds = currentFolds()
    val path = LocalPath.current
    val (locked, open) = block.notes.partition { it.number in LocalLockedNotes.current }
    val pictures = remember(open) { foldContents(open.flatMap { it.more }).pictures }
    val holds = listOfNotNull(
        open.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.footnote_count, it, it) },
        locked.size.takeIf { it > 0 }?.let { stringResource(R.string.redacted_count, it) },
        pictures.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.fold_pictures, it, it) },
    ).joinToString(" · ")
    FoldCard(stringResource(R.string.footnotes_title), holds, FoldKind.PLAIN, open = folds.isOpen(path), onTurn = {
        folds.turn(path)
    }, modifier = modifier) {
        FootnoteNotes(block, actions)
    }
}

@Composable
private fun FootnoteNotes(block: Block.Footnotes, actions: BlockActions) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        block.notes.forEach { note ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${note.number}.", Modifier.widthIn(min = 22.dp), fontFamily = FactFont, fontSize = TextSize.PLAIN, lineHeight = 26.sp)
                val locked = note.number in LocalLockedNotes.current
                Column {
                    SpanText(
                        if (locked) Redacted else note.spans,
                        actions,
                        style = BookText.copy(fontSize = TextSize.NAME, lineHeight = 26.sp),
                    )
                    if (!locked) More(note, actions)
                }
            }
        }
    }
}

/** A list or a picture in a note, after its words. */
@Composable
private fun More(note: Footnote, actions: BlockActions) {
    if (note.more.isNotEmpty()) CompositionLocalProvider(LocalQuoted provides true) { BlockColumnTight(note.more, actions) }
}

/** Comes up from below when a footnote's number is tapped: the words it belongs to, and the note. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FootnoteCard(number: Int, words: String, note: Footnote?, actions: BlockActions, onClose: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close = { scope.launch { sheet.hide() }.invokeOnCompletion { onClose() } }
    // A link in the note leaves the card first.
    val inside = remember(actions) {
        actions.copy(onLink = {
            close()
            actions.onLink(it)
        })
    }
    ModalBottomSheet(
        onClose,
        sheetState = sheet,
        shape = Rounding.Sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        dragHandle = null,
    ) {
        FootnoteContent(number, words, note, inside) { close() }
    }
}

/** What the footnote card shows, apart from the sheet it lies on. */
@Composable
internal fun FootnoteContent(number: Int, words: String, note: Footnote?, actions: BlockActions, onClose: () -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 24.dp)) {
        // The cross on the heading's line, whatever the note's length.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.footnote, number),
                Modifier.weight(1f),
                color = MaterialTheme.colorScheme.primary,
                fontFamily = FactFont,
                fontSize = TextSize.FINE,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
            )
            IconButton(onClose, Modifier.size(48.dp)) { Glyph(Glyphs.CLOSE, stringResource(R.string.close)) }
        }
        Column(Modifier.padding(end = 12.dp), Arrangement.spacedBy(12.dp)) {
            if (words.isNotEmpty()) {
                Text(
                    "“$words”",
                    Modifier.spokenAs(words),
                    fontFamily = BookFont,
                    fontSize = TextSize.HEADING,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                SheetLine()
            }
            if (note == null) {
                Stamp(stringResource(R.string.footnote_missing), MaterialTheme.colorScheme.error, small = true)
            } else {
                SpanText(note.spans, actions)
                // Places of its own, so a fold in the card isn't one of the page's.
                CompositionLocalProvider(LocalPath provides listOf(-number)) { More(note, actions) }
            }
        }
    }
}
