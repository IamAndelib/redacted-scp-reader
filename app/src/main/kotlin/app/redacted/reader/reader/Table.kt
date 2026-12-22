package app.redacted.reader.reader

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.model.Block

/** A longer table is a card: a window this many rows high that the table moves in. */
private const val WINDOW_ROWS = 5

/** Where a table is never a card: inside a table's cell, or as a list side by side ([ColumnTab]). */
internal val LocalInTable = compositionLocalOf { false }

/**
 * A table on the page: whole when it fits like a browser would show it and is at most [WINDOW_ROWS] rows long,
 * otherwise a card the table moves in, which expands to the whole table.
 */
@Composable
internal fun TableBlock(table: Block.Table, actions: BlockActions, modifier: Modifier = Modifier) {
    if (LocalInTable.current) return TableView(table, actions, modifier)
    val grid = remember(table) { Grid(table) }
    // Here, not in the card: in landscape for the full table, the page may then have room for the whole table.
    var open by rememberSaveable { mutableStateOf(false) }
    // The width at which the table was found too wide; at another width it is measured again.
    var cardAt by rememberSaveable(table) { mutableIntStateOf(-1) }
    // How high the card was: while the table is measured again it keeps that room, so the page doesn't move under
    // the reader, who would otherwise find the next block on top.
    var cardHigh by rememberSaveable(table) { mutableIntStateOf(0) }
    if (cardAt >= 0 || grid.rows > WINDOW_ROWS) {
        Box(
            modifier.layout { measurable, constraints ->
                if (cardAt >= 0 && constraints.maxWidth != cardAt) cardAt = -1
                val placeable = measurable.measure(constraints)
                cardHigh = placeable.height
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            },
        ) { TableCard(table, grid, actions) { open = true } }
    } else {
        Layout({ TableView(table, actions) }, modifier) { measurables, constraints ->
            val whole = measurables.single()
            val room = constraints.maxWidth
            // The table is asked how narrow and how wide it can be before it is shown.
            if (room != Constraints.Infinity &&
                !fits(whole.minIntrinsicWidth(Constraints.Infinity), whole.maxIntrinsicWidth(Constraints.Infinity), grid.columns, room)
            ) {
                cardAt = room
                layout(room, cardHigh) {}
            } else {
                val placeable = whole.measure(constraints)
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
        }
    }
    // Turned sideways, the page is shorter and may scroll this card out of the list: it stays while the table is open.
    val pins = LocalPinnableContainer.current
    DisposableEffect(open, pins) {
        val pin = if (open) pins?.pin() else null
        onDispose { pin?.release() }
    }
    if (open) TableScreen(table, grid, actions) { open = false }
}

/**
 * A table too wide or too long for the page, as a card: what it holds, then a window [WINDOW_ROWS] rows high that the
 * table moves in both ways, its heading and row names staying; the edges fade where there is more. At the window's end
 * it stops; the next touch there moves the page. Expand table shows it whole.
 */
@Composable
private fun TableCard(table: Block.Table, grid: Grid, actions: BlockActions, onExpand: () -> Unit) {
    val ground = MaterialTheme.colorScheme.surfaceContainerLow
    val across = rememberScrollState()
    val down = rememberScrollState()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(ground).padding(top = 12.dp)) {
        Row(Modifier.padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Glyph(Glyphs.TABLE, null, size = 16.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(tableSize(grid), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        val stops = remember { StopsAtEnd() }
        Box(Modifier.padding(top = 4.dp).nestedScroll(stops).onTouch(stops::begin)) {
            TableView(table, actions, Modifier, scroll = across, fit = false, down = down, window = WINDOW_ROWS)
            val fade = 56.dp
            if (across.canScrollForward) {
                Box(
                    Modifier.testTag(
                        "fade-end",
                    ).matchParentSize().wrapContentWidth(
                        Alignment.End,
                    ).width(fade).background(Brush.horizontalGradient(listOf(Color.Transparent, ground))),
                )
            }
            if (down.canScrollForward) {
                Box(
                    Modifier.testTag(
                        "fade-bottom",
                    ).matchParentSize().wrapContentHeight(
                        Alignment.Bottom,
                    ).height(fade / 2).background(Brush.verticalGradient(listOf(Color.Transparent, ground))),
                )
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
        TextAction(
            stringResource(R.string.expand_table, pluralStringResource(R.plurals.table_rows, grid.rows, grid.rows)),
            onExpand,
            Modifier.padding(horizontal = 6.dp),
            glyph = Glyphs.EXPAND,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private fun Modifier.onTouch(begin: () -> Unit) = pointerInput(begin) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        begin()
    }
}

/** Keeps the page still for the whole touch that moved the table, its flick included. */
private class StopsAtEnd : NestedScrollConnection {
    private var moved = false

    /** A new touch, maybe while the last one's flick still runs. */
    fun begin() {
        moved = false
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (consumed.y != 0f) moved = true
        return if (moved) Offset(0f, available.y) else Offset.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        val stops = moved
        moved = false
        return if (stops) Velocity(0f, available.y) else Velocity.Zero
    }
}

@Composable
private fun tableSize(grid: Grid) = stringResource(
    R.string.table_size,
    pluralStringResource(R.plurals.table_columns, grid.columns, grid.columns),
    pluralStringResource(R.plurals.table_rows, grid.rows, grid.rows),
)

/**
 * The whole table over the screen; its first column and header row stay while it slides. It opens the way the phone is
 * held and turns only by its mark.
 */
@Composable
private fun TableScreen(table: Block.Table, grid: Grid, actions: BlockActions, onClose: () -> Unit) {
    // What the reader chose with the mark; until then the screen follows the phone.
    var chosen by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val sideways = chosen ?: (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE)
    chosen?.let { Landscape(it) }
    PageDialog(onClose, MaterialTheme.colorScheme.surface) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(end = 4.dp),
                    Arrangement.spacedBy(4.dp),
                    Alignment.CenterVertically,
                ) {
                    IconButton(onClose) { Glyph(Glyphs.CLOSE, stringResource(R.string.close)) }
                    Text(tableSize(grid), Modifier.weight(1f).testTag("table-title"), fontWeight = FontWeight.SemiBold)
                    TurnMark(sideways, { chosen = !sideways })
                }
                CompositionLocalProvider(LocalInTable provides true) {
                    TableView(table, actions, Modifier.padding(horizontal = 12.dp).weight(1f, fill = false), pan = true)
                }
            }
        }
    }
}
