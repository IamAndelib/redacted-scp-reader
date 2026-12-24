package app.redacted.reader.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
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

    /** What sets the text's lines anew when it changes, besides the page's width. */
    var type by mutableStateOf<Any>(Unit)

    /** The width and [type] that [here] was last put back on top for. */
    private var settled by mutableStateOf<Any?>(null)

    /** The width and [type] the text was last laid out with. */
    private var laid: Any? = null

    suspend fun goTo(place: Place) {
        // Also for a page that is being put back just now: it goes there then.
        index = place.index
        part = place.part
        list.scrollToItem(place.index)
        // The page can have become shorter since.
        list.heightOf(place.index)?.let { list.scrollToItem(place.index, (place.part * it).roundToInt()) }
    }

    /** Keeps [here] up to date. */
    internal suspend fun follow() {
        snapshotFlow { list.layoutInfo.visibleItemsInfo }.first { it.isNotEmpty() }
        putBack()
        // Right after a jump the new item has no height yet. It counts as soon as it has one.
        snapshotFlow {
            val item = list.firstVisibleItemIndex
            (list.layoutInfo.viewportSize.width to type) to list.heightOf(item)?.let {
                Place(item, (list.firstVisibleItemScrollOffset.toFloat() / it).coerceIn(0f, 1f))
            }
        }.collect { (set, seen) ->
            if (set != settled) {
                // The lines were set anew (the phone turned, the text grew): the list kept its pixels, which lead
                // elsewhere in paragraphs of another height. The same part of the same paragraph goes back on top.
                putBack()
            } else if (seen != null) {
                index = seen.index
                part = seen.part
            }
        }
    }

    internal fun laidOut(width: Int) {
        laid = width to type
    }

    /**
     * How far from where the list has the page it is drawn, in pixels, on a page this [width]. The list learns a paragraph's
     * new height only by drawing it, and moves one or two pictures later: until then this keeps the same words on top.
     */
    internal fun drawnOff(width: Int): Int {
        if (width to type == settled) return 0
        val top = list.layoutInfo.visibleItemsInfo.find { it.index == index && it.size > 0 } ?: return 0
        val off = -top.offset - (part * top.size).roundToInt()
        // At its ends the page can't move further, so it won't be put there either.
        return if (if (off < 0) list.canScrollForward else list.canScrollBackward) off else 0
    }

    /**
     * Puts the page back so that [here] is on top, without taking the list from a scroll: a finger may be on the page,
     * and a scroll that has to wait for it would be cancelled, and with it the following of the place.
     */
    private suspend fun putBack() {
        // By the height it had, near enough to have the words around it drawn too.
        moveTo(list.heightOf(index) ?: 0)
        // The paragraph's new height is known once it has been measured there.
        repeat(2) { withFrameNanos { } }
        if (list.heightOf(index) == null) {
            // It got so much lower that all of it went off the top.
            moveTo(0)
            repeat(2) { withFrameNanos { } }
        }
        list.heightOf(index)?.let(::moveTo)
        // The height is that of the lines laid out last; a slider may have set others since.
        settled = laid
    }

    private fun moveTo(height: Int) = list.requestScrollToItem(index, (part * height).roundToInt())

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
    // Before the text is measured and drawn with it.
    SideEffect { place.type = type }
    LaunchedEffect(place) { place.follow() }
    return place
}

/** The list of [place], drawn where the reader is also in the moment its text is set anew. */
internal fun Modifier.drawnAt(place: ReadingPlace) = layout { list, room ->
    val laid = list.measure(room)
    place.laidOut(laid.width)
    layout(laid.width, laid.height) { laid.place(0, 0) }
}.drawWithContent {
    translate(top = place.drawnOff(size.width.toInt()).toFloat()) { this@drawWithContent.drawContent() }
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
