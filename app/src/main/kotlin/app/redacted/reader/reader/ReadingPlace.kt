package app.redacted.reader.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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

    internal suspend fun follow() {
        snapshotFlow { list.layoutInfo.visibleItemsInfo }.first { it.isNotEmpty() }
        goTo(here)
        var size = list.layoutInfo.viewportSize
        // Right after a jump the new item has no height yet. It counts as soon as it has one.
        snapshotFlow {
            val item = list.firstVisibleItemIndex
            list.layoutInfo.viewportSize to list.heightOf(item)?.let {
                Place(item, (list.firstVisibleItemScrollOffset.toFloat() / it).coerceIn(0f, 1f))
            }
        }.collect { (viewport, seen) ->
            if (viewport != size) {
                // The page got another size (the phone turned): the list kept its pixels, which in shorter paragraphs
                // lead further on. The part of the same paragraph goes back to the top instead.
                size = viewport
                goTo(here)
            } else if (seen != null) {
                index = seen.index
                part = seen.part
            }
        }
    }

    companion object {
        internal val Saver = listSaver<ReadingPlace, Float>(
            save = { listOf(it.index.toFloat(), it.part) },
            restore = { (index, part) -> ReadingPlace(Place(index.toInt(), part)) },
        )
    }
}

@Composable
fun rememberReadingPlace(): ReadingPlace {
    val place = rememberSaveable(saver = ReadingPlace.Saver) { ReadingPlace(Place(0, 0f)) }
    LaunchedEffect(place) { place.follow() }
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
