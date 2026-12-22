package app.redacted.reader.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.redacted.reader.R
import app.redacted.reader.afterTouch
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.model.Block
import kotlinx.coroutines.launch

/** A list side by side shows this many entries until Show all. */
private const val FIRST_ENTRIES = 5

/** The height of the tabs, and the space between them and the list. */
private val TabsAbove = 62.dp

/** How many entries [blocks] hold: a list's items and a table's rows. */
internal fun entries(blocks: List<Block>): Int = blocks.sumOf {
    when (it) {
        is Block.ListBlock -> it.items.size
        is Block.Table -> it.rows.size
        else -> 0
    }
}

/** [blocks] cut after their first [most] entries; what comes before the first entry stays (a list's name). */
internal fun firstEntries(blocks: List<Block>, most: Int): List<Block> {
    var left = most
    return blocks.mapNotNull { block ->
        when {
            block is Block.ListBlock -> block.takeIf { left > 0 }?.copy(items = block.items.take(left))?.also { left -= it.items.size }
            block is Block.Table -> block.takeIf { left > 0 }?.copy(rows = block.rows.take(left))?.also { left -= it.rows.size }
            left == most -> block
            else -> null
        }
    }
}

/**
 * What one of the lists side by side holds: its first entries, and Show all N for the rest, or Show less under them. A
 * table in it reads as a list, plain and whole, never a card of its own.
 */
@Composable
internal fun ColumnTab(blocks: List<Block>, actions: BlockActions) {
    val count = entries(blocks)
    var all by rememberSaveable(blocks) { mutableStateOf(false) }
    val top = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    // Where the list starts, its tabs above it included.
    val start = with(LocalDensity.current) { Rect(0f, -TabsAbove.toPx(), 1f, 1f) }
    Column(Modifier.fillMaxWidth().bringIntoViewRequester(top), Arrangement.spacedBy(12.dp)) {
        CompositionLocalProvider(LocalInTable provides true) {
            TabContent(if (all) blocks else firstEntries(blocks, FIRST_ENTRIES), actions)
        }
    }
    if (count <= FIRST_ENTRIES) return
    TextAction(
        if (all) stringResource(R.string.show_less) else stringResource(R.string.show_all, count),
        afterTouch {
            if (all) {
                // Back to the list's start first: closed under the reader's eyes, it would leave them far below it.
                scope.launch {
                    try {
                        top.bringIntoView(start)
                    } finally {
                        all = false
                    }
                }
            } else {
                all = true
            }
        },
        glyph = if (all) Glyphs.MINUS else Glyphs.EXPAND,
        color = MaterialTheme.colorScheme.primary,
    )
}
