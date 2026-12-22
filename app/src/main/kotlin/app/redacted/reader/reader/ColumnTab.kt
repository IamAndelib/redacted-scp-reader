package app.redacted.reader.reader

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import app.redacted.reader.R
import app.redacted.reader.afterTouch
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.model.Block

/** A list side by side shows this many entries until Show all. */
private const val FIRST_ENTRIES = 5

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
 * What one of the lists side by side holds: its first entries, and Show all N for the rest. A table in it reads as a
 * list, plain and whole, never a card of its own.
 */
@Composable
internal fun ColumnTab(blocks: List<Block>, actions: BlockActions) {
    val count = entries(blocks)
    var all by rememberSaveable(blocks) { mutableStateOf(false) }
    val long = count > FIRST_ENTRIES && !all
    CompositionLocalProvider(LocalInTable provides true) { TabContent(if (long) firstEntries(blocks, FIRST_ENTRIES) else blocks, actions) }
    if (long) {
        TextAction(
            stringResource(R.string.show_all, count),
            afterTouch {
                all = true
            },
            glyph = Glyphs.EXPAND,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
