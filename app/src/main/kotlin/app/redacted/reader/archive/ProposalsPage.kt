package app.redacted.reader.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.BookFont
import app.redacted.reader.designsystem.FolderFan
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.liesLow
import app.redacted.reader.model.PROPOSALS
import app.redacted.reader.model.Proposal
import app.redacted.reader.model.fileName
import app.redacted.reader.reader.Declassifying
import app.redacted.reader.reader.ReadingProblem

/** Beyond this text size the count and the card would leave the list no room, so they slide away with it. */
private const val LARGE = 1.3f

/** The files that all claim the number 001, by the series they were written in, and a card that opens any one of them. */
@Composable
internal fun ProposalsPage(state: ProposalsState, actions: ArchiveActions, onRetry: () -> Unit) {
    val files = state.proposals
    // Not the same one twice in a row, which would look as if nothing had been drawn.
    var drawn by rememberSaveable { mutableStateOf<String?>(null) }
    val random = { from: Rect? ->
        val slug = files.map { it.slug }.let { all -> all.filter { it != drawn }.ifEmpty { all } }.random()
        drawn = slug
        actions.onOpen(slug, from)
    }
    val slides = liesLow() || LocalDensity.current.fontScale > LARGE
    val top: (@Composable () -> Unit)? = if (files.isEmpty()) null else ({ Top(files.size, random) })
    ArchiveFrame(
        fileName(PROPOSALS),
        view = null,
        actions,
        back = actions.onBack,
        pinned = top?.takeUnless { slides }?.let { { it() } },
    ) { room ->
        when {
            top != null -> {
                if (slides) wide("top") { Box(Modifier.padding(bottom = 10.dp)) { top() } }
                files.groupBy { it.series }.forEach { (series, those) -> claims(series, those, room, actions.onOpen) }
            }

            state.problem != null -> wide("problem") { ReadingProblem(state.problem, onRetry) }

            else -> wide("waiting") { Declassifying(Modifier.fillMaxWidth().padding(top = 80.dp)) }
        }
    }
}

private fun LazyGridScope.claims(series: Int, files: List<Proposal>, room: Room, onOpen: OpenFile) {
    wide("series $series") { ShelfHeading(seriesName(series), files.size.toString()) }
    itemsIndexed(files, { _, file -> file.slug }) { index, file ->
        ProposalRow(file, isLast = isInLastRow(index, files.size, room.columns), onOpen)
    }
}

@Composable
private fun Top(count: Int, onRandom: (from: Rect?) -> Unit) = Column {
    Text(
        pluralStringResource(R.plurals.proposals_count, count, count),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    )
    RandomCard(count, onRandom)
}

/** Three folders pulled from the stack: tapped, one of them opens. */
@Composable
private fun RandomCard(count: Int, onRandom: (from: Rect?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.padding(top = 12.dp).clip(RoundedCornerShape(8.dp)).background(colors.surfaceContainer).opensFrom(onRandom)
            .fillMaxWidth().heightIn(min = 76.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        Arrangement.spacedBy(16.dp),
        Alignment.CenterVertically,
    ) {
        FolderFan(edge = colors.surfaceContainer)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.random_file), fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.random_of, count), color = colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Icon(painterResource(R.drawable.shuffle), null, Modifier.size(21.dp), colors.primary)
    }
}

@Composable
private fun ProposalRow(file: Proposal, isLast: Boolean, onOpen: OpenFile) = Column {
    Row(
        Modifier.overMargins().opensFrom { onOpen(file.slug, it) }.fillMaxWidth().heightIn(min = 62.dp).padding(horizontal = Side),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(
                file.title,
                fontFamily = BookFont,
                fontSize = 17.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                file.codeName,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Glyph(Glyphs.NEXT, null, size = 16.dp, color = MaterialTheme.colorScheme.primary)
    }
    if (!isLast) HorizontalDivider()
}
