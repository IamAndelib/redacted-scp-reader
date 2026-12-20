package app.redacted.reader.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first

/**
 * Keeps the reader's place when the page gets wider or the text larger. A paragraph has another height then, so this
 * remembers which part of it was at the top, not how many pixels.
 */
@Composable
fun rememberReadingPlace(): LazyListState {
    var index by rememberSaveable { mutableIntStateOf(0) }
    var part by rememberSaveable { mutableFloatStateOf(0f) }
    val list = remember { LazyListState(index) }
    LaunchedEffect(list) {
        snapshotFlow { list.layoutInfo.visibleItemsInfo }.first { it.isNotEmpty() }
        // The page can have become shorter since.
        list.heightOf(index)?.let { list.scrollToItem(index, (part * it).toInt()) }
        snapshotFlow { list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset }.collect { (item, offset) ->
            list.heightOf(item)?.let {
                index = item
                part = (offset.toFloat() / it).coerceIn(0f, 1f)
            }
        }
    }
    return list
}

private fun LazyListState.heightOf(item: Int): Int? =
    layoutInfo.visibleItemsInfo.find { it.index == item }?.size?.takeIf { it > 0 }
