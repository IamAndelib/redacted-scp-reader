package app.redacted.reader.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInWindow
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/**
 * Where the reader is. It stays the same place when the page gets wider or the text larger: a paragraph has another
 * height then, so this remembers which part of it was at the top, not how many pixels.
 */
class ReadingPlace(start: Place) {
    private var index by mutableIntStateOf(start.index)
    private var part by mutableFloatStateOf(start.part)
    val list = LazyListState(start.index)
    val here: Place get() = Place(index, part)

    suspend fun goTo(place: Place) {
        list.scrollToItem(place.index)
        // The page can have become shorter since.
        list.heightOf(place.index)?.let { list.scrollToItem(place.index, (place.part * it).roundToInt()) }
    }

    /** Keeps [here] up to date. [type] is what sets the text's lines anew when it changes, besides the page's width. */
    internal suspend fun follow(type: () -> Any) {
        snapshotFlow { list.layoutInfo.visibleItemsInfo }.first { it.isNotEmpty() }
        putBack(here)
        var lines = list.layoutInfo.viewportSize.width to type()
        // Right after a jump the new item has no height yet. It counts as soon as it has one.
        snapshotFlow {
            val item = list.firstVisibleItemIndex
            (list.layoutInfo.viewportSize.width to type()) to list.heightOf(item)?.let {
                Place(item, (list.firstVisibleItemScrollOffset.toFloat() / it).coerceIn(0f, 1f))
            }
        }.collect { (set, seen) ->
            if (set != lines) {
                // The lines were set anew (the phone turned, the text grew): the list kept its pixels, which lead
                // elsewhere in paragraphs of another height. The same part of the same paragraph goes back on top.
                lines = set
                putBack(here)
            } else if (seen != null) {
                index = seen.index
                part = seen.part
            }
        }
    }

    /**
     * Puts [place] back on top without taking the list from a scroll: a finger may be on the page, and a scroll
     * that has to wait for it would be cancelled, and with it the following of the place.
     */
    private suspend fun putBack(place: Place) {
        // By the height it had, so the page stays put until the new one is known: a visit to its top would show as a jump.
        list.requestScrollToItem(place.index, list.heightOf(place.index)?.let { (place.part * it).roundToInt() } ?: 0)
        // The paragraph's new height is known once it has been measured there.
        repeat(2) { withFrameNanos { } }
        list.heightOf(place.index)?.let { list.requestScrollToItem(place.index, (place.part * it).roundToInt()) }
    }

    companion object {
        internal val Saver = listSaver<ReadingPlace, Float>(
            save = { listOf(it.index.toFloat(), it.part) },
            restore = { (index, part) -> ReadingPlace(Place(index.toInt(), part)) },
        )
    }
}

/** The reader's place on a page whose text is set by [type] (the text's sizes): it is kept when they change. It begins at [start]. */
@Composable
fun rememberReadingPlace(type: Any, start: () -> Place = { Place(0, 0f) }): ReadingPlace {
    val place = rememberSaveable(saver = ReadingPlace.Saver) { ReadingPlace(start()) }
    val lines by rememberUpdatedState(type)
    LaunchedEffect(place) { place.follow { lines } }
    return place
}

/** When a picture above the top of the screen gets its real height, the text below it stays where it is. */
fun BlockActions.holding(list: LazyListState, item: Int): BlockActions = copy(
    onResize = { picture, more ->
        val seen = picture.boundsInWindow()
        val startsAbove = seen.isEmpty || picture.positionInWindow().y < seen.top - 1
        if (item == list.firstVisibleItemIndex && startsAbove) {
            // Below zero when the picture is lower than its room was: then what is above it comes into view.
            list.requestScrollToItem(item, list.firstVisibleItemScrollOffset + more.roundToInt())
        }
    },
)

private fun LazyListState.heightOf(item: Int): Int? = layoutInfo.visibleItemsInfo.find { it.index == item }?.size?.takeIf { it > 0 }
