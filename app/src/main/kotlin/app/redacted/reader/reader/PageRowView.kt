package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.TextSize

/** So many folds around another are named; of more, only the last ones. */
private const val NAMED_FOLDS = 3

/** So many letters of each name: some are whole sentences. */
private const val NAME_LETTERS = 24

/**
 * One row of the page's list (see [pageRows]), [WidestText] wide at most, with the room above it. Inside a fold the
 * card's ground fills that room too, so the card stays one.
 */
@Composable
internal fun PageRowView(row: PageRow, actions: BlockActions, modifier: Modifier = Modifier) {
    val gap = LocalPageStyle.current.gap
    val wide = modifier.widthIn(max = WidestText).fillMaxWidth()
    when (row) {
        is BlockRow -> CompositionLocalProvider(
            LocalPath provides row.path,
            LocalSiblings provides row.siblings,
            LocalFlatFold provides row.flat,
            LocalGround provides (row.frame?.let { foldGround(it.kind) } ?: Color.Unspecified),
        ) {
            val card = row.frame?.kind
            when {
                card != null -> BlockView(
                    row.block,
                    actions,
                    wide.foldSide(card).padding(start = card.start, end = card.end, top = if (row.first) 4.dp else gap),
                )

                row.within.isNotEmpty() -> Column(wide.padding(top = gap)) {
                    Within(row.within)
                    BlockView(row.block, actions)
                }

                else -> BlockView(row.block, actions, wide.padding(top = gap))
            }
        }

        is CardEdge -> FoldEdge(row.frame.kind, row.top, if (row.top) wide.padding(top = gap) else wide)
    }
}

/** The names of the folds around one that has the page to itself: "EARLIER VERSIONS › VERSION 2". */
@Composable
private fun Within(folds: List<String>) = DisableSelection {
    val unnamed = stringResource(R.string.fold_unnamed)
    val named = folds.takeLast(NAMED_FOLDS).map { it.ifBlank { unnamed }.shortened() }
    val way = (if (folds.size > NAMED_FOLDS) listOf("…") + named else named).joinToString(" › ")
    Text(
        way.uppercase(),
        Modifier.padding(bottom = 6.dp).spokenAs(way),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontFamily = FactFont,
        fontSize = TextSize.FINE,
        lineHeight = 18.sp,
        letterSpacing = 0.4.sp,
    )
}

/** Cut after a whole word where it is long. */
internal fun String.shortened(): String = if (length <=
    NAME_LETTERS
) {
    this
} else {
    take(NAME_LETTERS + 1).substringBeforeLast(' ', take(NAME_LETTERS)).trimEnd(' ', ',', '.', ':') + "…"
}
