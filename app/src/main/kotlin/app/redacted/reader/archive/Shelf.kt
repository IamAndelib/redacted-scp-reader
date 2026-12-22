package app.redacted.reader.archive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.fadeWhereMore

/** The room at both sides of the archive's screens. */
internal val Side = 24.dp

/** What a shelf holds. With [onOpen] the words are a link and the whole line opens it. */
@Composable
internal fun ShelfHeading(name: String, detail: String = "", onOpen: (() -> Unit)? = null) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
        .then(if (onOpen != null) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier)
        .semantics { heading() }.heightIn(min = 48.dp),
    Arrangement.spacedBy(10.dp),
    Alignment.CenterVertically,
) {
    Text(
        name,
        color = if (onOpen != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
        textDecoration = if (onOpen != null) TextDecoration.Underline else null,
    )
    if (detail.isNotEmpty()) Detail(detail)
    if (onOpen != null) {
        Spacer(Modifier.weight(1f))
        Glyph(Glyphs.NEXT, null, size = 16.dp, color = MaterialTheme.colorScheme.primary)
    }
}

/** Numbers beside a name. */
@Composable
internal fun Detail(text: String, modifier: Modifier = Modifier) = Text(
    text,
    modifier,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontFamily = FactFont,
    fontSize = 12.sp,
    lineHeight = 16.sp,
)

/** A row of folders that slides sideways, past the margin to the edge of the screen. */
@Composable
internal fun Shelf(count: Int, key: (Int) -> Any, titled: Boolean, onOpen: (slug: String) -> Unit, file: (Int) -> StackFile) {
    val state = rememberLazyListState()
    LazyRow(
        Modifier.reachesEdge().fillMaxWidth().fadeWhereMore(state, 48.dp),
        state,
        PaddingValues(end = Side),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom,
    ) { items(count, key) { StackFolder(file(it), titled, onOpen) } }
}

private fun Modifier.reachesEdge() = layout { measurable, constraints ->
    val wide = constraints.maxWidth + Side.roundToPx()
    val row = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
    layout(constraints.maxWidth, row.height) { row.placeRelative(0, 0) }
}
