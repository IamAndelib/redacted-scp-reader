package app.redacted.reader.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.archive.LocalStacks
import app.redacted.reader.archive.Slot
import app.redacted.reader.archive.calledToo
import app.redacted.reader.archive.mark
import app.redacted.reader.archive.name
import app.redacted.reader.designsystem.BookFont
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Folder
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.model.ArticleType
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.minutes
import app.redacted.reader.model.steps
import kotlinx.coroutines.launch

/** Comes up from below when the reader taps a link to another file: what it is, before leaving this one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrossReference(reference: Reference, from: String, onAccess: () -> Unit, onRetry: () -> Unit, onClose: () -> Unit) {
    val state = reference.state.steady(about = reference.slug).now
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onClose,
        sheetState = sheet,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        dragHandle = null,
    ) {
        Box {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(20.dp)) {
                FileLine(reference.copy(state = state), from)
                val problem = (state as? ReaderState.Problem)?.kind
                // The list can be older than the page: once the page is there, it counts.
                val unassigned = !LocalStacks.current.file(reference.slug).written && state !is ReaderState.Shown
                if (unassigned) return@Column
                if (problem == null) {
                    Button(onAccess, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(6.dp)) {
                        Text(stringResource(R.string.access_file))
                    }
                } else if (problem != ProblemKind.NOT_FOUND) {
                    TextAction(stringResource(R.string.try_again), onRetry, Modifier.offset(x = -LINK_SIDE))
                }
            }
            IconButton({
                scope.launch { sheet.hide() }.invokeOnCompletion { onClose() }
            }, Modifier.align(Alignment.TopEnd).padding(8.dp).size(48.dp)) {
                Glyph(Glyphs.CLOSE, stringResource(R.string.close))
            }
        }
    }
}

@Composable
private fun FileLine(reference: Reference, from: String) =
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
        val article = (reference.state as? ReaderState.Shown)?.article
        val label = article?.classes?.firstOrNull()
        // A page without a number goes by its address until it comes: then by its own title.
        val known = LocalStacks.current.file(reference.slug)
        val name = article?.title?.takeIf { known.mark == null } ?: known.name
        val unassigned = !known.written && article == null
        CardFolder(known.mark, label?.main ?: known.objectClass, known.opened, unassigned)
        Column {
            Text(
                stringResource(
                    when (steps(from, reference.slug)) {
                        1 -> R.string.next_file
                        -1 -> R.string.previous_file
                        else -> R.string.cross_reference
                    },
                ),
                // Room for the cross.
                Modifier.padding(end = 36.dp),
                color = MaterialTheme.colorScheme.primary,
                fontFamily = FactFont,
                autoSize = with(LocalDensity.current) { TextAutoSize.StepBased(12.dp.toSp(), maxOf(12.sp.toPx(), 12.1.dp.toPx()).toSp()) },
                maxLines = 1,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
            )
            Text(
                name,
                Modifier.padding(end = 36.dp).semantics {
                    heading()
                },
                fontFamily = BookFont,
                fontSize = 27.sp,
                lineHeight = 33.sp,
                fontWeight = FontWeight.SemiBold,
            )
            known.calledToo?.takeUnless { unassigned }?.let {
                Text(it, fontFamily = BookFont, fontSize = 17.sp, lineHeight = 23.sp)
            }
            // A file with a title on the list was assigned, whatever became of its page.
            val isGone = known.title.isNotEmpty() && (reference.state as? ReaderState.Problem)?.kind == ProblemKind.NOT_FOUND
            val facts = when {
                unassigned -> stringResource(R.string.unassigned)
                known.number != null && isGone -> stringResource(R.string.stamp_not_found)
                else -> facts(reference.state)
            }
            Text(
                facts,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FactFont,
                fontSize = 14.sp,
                lineHeight = 21.sp,
            )
        }
    }

@Composable
private fun CardFolder(number: String?, objectClass: ObjectClass?, opened: Boolean, unassigned: Boolean) = if (unassigned) {
    Slot(number.orEmpty(), Modifier.size(84.dp, 66.dp))
} else {
    Folder(number, objectClass, paper = if (opened) ({ 0f }) else null)
}

/** The class and length of a file, or how far it has come. */
@Composable
private fun facts(state: ReaderState): String = when (state) {
    ReaderState.Loading -> stringResource(R.string.retrieving)

    is ReaderState.Problem -> stringResource(state.kind.message)

    is ReaderState.Shown -> listOfNotNull(
        state.article.classes.firstOrNull()?.let { className(it) } ?: kind(state.article.type),
        readingTime(minutes(state.article.blocks)),
    ).joinToString(" · ")
}

/** What a page is when it isn't a numbered file with a class: a tale, a hub. Null for files and the rest. */
@Composable
private fun kind(type: ArticleType): String? = when (type) {
    ArticleType.TALE -> R.string.kind_tale
    ArticleType.GOI_FORMAT -> R.string.kind_goi_format
    ArticleType.HUB -> R.string.kind_hub
    ArticleType.SUPPLEMENT -> R.string.kind_supplement
    ArticleType.LOG -> R.string.kind_log
    ArticleType.ART -> R.string.kind_art
    ArticleType.GUIDE -> R.string.kind_guide
    ArticleType.SCP, ArticleType.OTHER -> null
}?.let { stringResource(it) }
