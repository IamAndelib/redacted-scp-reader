package app.redacted.reader.archive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.afterTouch
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.designsystem.fadeWhereMore
import app.redacted.reader.reader.TextAction

/** The room at both sides of the archive's screens. */
internal val Side = 24.dp

/** What a shelf holds. With [onOpen] the name is a link, and the arrow at the end leads there too, each with its own answer. */
@Composable
internal fun ShelfHeading(name: String, detail: String = "", onOpen: (() -> Unit)? = null) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp),
    Arrangement.spacedBy(10.dp),
    Alignment.CenterVertically,
) {
    // One for both: tapped together they open it once.
    val open = onOpen?.let { afterTouch(it) }
    val style = LocalTextStyle.current.copy(fontSize = TextSize.NAME, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
    // With large text the numbers go below the name, and the arrow stays in the row.
    FlowRow(Modifier.weight(1f), Arrangement.spacedBy(10.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        if (open == null) {
            Text(name, Modifier.semantics { heading() }, style = style)
        } else {
            TextAction(name, open, Modifier.semantics { heading() }, style = style, inLine = true)
        }
        if (detail.isNotEmpty()) Detail(detail)
    }
    if (open != null) ToTheWhole(open)
}

/** The arrow at the end of a heading. Its touch shows in a circle that keeps clear of what is around it. */
@Composable
private fun ToTheWhole(onOpen: () -> Unit) {
    val touches = remember { MutableInteractionSource() }
    Box(
        // Its circle is less wide than what answers the finger: the arrow in it ends at the margin.
        // The same as the name, which a screen reader already offers.
        Modifier.offset(x = 16.dp).clearAndSetSemantics { testTag = "shelf-arrow" }
            .clickable(touches, indication = null, onClick = onOpen).size(48.dp),
        Alignment.Center,
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).indication(touches, ripple()), Alignment.Center) {
            Glyph(Glyphs.NEXT, null, size = 16.dp, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Numbers beside a name. */
@Composable
internal fun Detail(text: String, modifier: Modifier = Modifier) = Text(
    text,
    modifier,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontFamily = FactFont,
    fontSize = TextSize.FINE,
    lineHeight = 16.sp,
)

/** What the archive has to say about the files below. */
@Composable
internal fun Remark(text: String) =
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = TextSize.PLAIN, lineHeight = 19.sp)

/** The most folders on a shelf: beyond them it is quicker to open the whole. */
private const val ON_SHELF = 10

/** The first folders in a row that slides sideways, past the margin to the edge of the screen; then [onAll] shows all of [name]. */
@Composable
internal fun Shelf(
    count: Int,
    key: (Int) -> Any,
    titled: Boolean,
    onOpen: OpenFile,
    name: String,
    onAll: () -> Unit,
    file: (Int) -> StackFile,
) {
    val state = rememberLazyListState()
    LazyRow(
        Modifier.reachesEdge().fillMaxWidth().fadeWhereMore(state),
        state,
        PaddingValues(end = Side),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(minOf(count, ON_SHELF), key) { StackFolder(file(it), titled, onOpen) }
        if (count > ON_SHELF) item("all") { ShowAll(name, onAll) }
    }
}

/** The link to the rest of a shelf or a list; a screen reader says of what. */
@Composable
internal fun ShowAll(name: String, onAll: () -> Unit) {
    val said = stringResource(R.string.show_whole_of, name)
    TextAction(
        stringResource(R.string.show_whole),
        afterTouch(onAll),
        Modifier.semantics {
            contentDescription = said
        },
        glyphAfter = Glyphs.NEXT,
    )
}

private fun Modifier.reachesEdge() = layout { measurable, constraints ->
    val wide = constraints.maxWidth + Side.roundToPx()
    val row = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
    layout(constraints.maxWidth, row.height) { row.placeRelative(0, 0) }
}
