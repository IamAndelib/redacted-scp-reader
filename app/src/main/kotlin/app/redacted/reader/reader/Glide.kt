package app.redacted.reader.reader

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import kotlin.math.abs

/** Half of a long way, and a short way whole, in milliseconds. */
private const val HALF_MILLIS = 260
private const val SHORT_MILLIS = 420

/** How many screens of a long way are seen at its beginning, and again at its end. */
private const val SEEN_SCREENS = 1.5f

/** By the look of it so many screens away, a place needs no measuring to count as far. */
private const val SURELY_FAR = 8

/** A step of the measuring, in screens, and the most of them: together a little more than what a long way shows. */
private const val STEP = 0.9f
private const val STEPS = 4

/** The two halves meet at the same speed. */
private val SpeedUp = Easing { it * it }
private val SlowDown = Easing { 1 - (1 - it) * (1 - it) }

/**
 * Moves fast to where [land] puts the page. A long way takes no longer than a short one and is not drawn whole: the page
 * speeds up, skips the middle, and slows down to its place. A finger on the page stops it.
 */
internal suspend fun LazyListState.glideTo(land: suspend () -> Unit) {
    val from = Spot(firstVisibleItemIndex, firstVisibleItemScrollOffset)
    // Nothing of this is drawn: it all happens within one frame.
    land()
    val to = Spot(firstVisibleItemIndex, firstVisibleItemScrollOffset)
    if (to == from) return
    val way = if (to > from) 1 else -1
    val near = wayFrom(from, to, way)
    scrollToItem(from.item, from.offset)
    if (near != null) {
        animateScrollBy(near, tween(SHORT_MILLIS, easing = FastOutSlowInEasing))
    } else {
        val half = way * SEEN_SCREENS * layoutInfo.viewportSize.height
        animateScrollBy(half, tween(HALF_MILLIS, easing = SpeedUp))
        scrollToItem(to.item, to.offset)
        scrollBy(-half)
        animateScrollBy(half, tween(HALF_MILLIS, easing = SlowDown))
    }
    // To the pixel, also when a picture on the way got its height meanwhile.
    scrollToItem(to.item, to.offset)
}

/** To the very end of the last item, which can be higher than the screen. */
internal suspend fun LazyListState.goToEnd() {
    scrollToItem((layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
    scrollBy(FAR)
}

/** More than any end of a file is high. */
private const val FAR = 100_000f

/** A place in the list: the item at the top, and how much of it is above the screen. */
private data class Spot(val item: Int, val offset: Int) : Comparable<Spot> {
    override fun compareTo(other: Spot) = compareValuesBy(this, other, Spot::item, Spot::offset)
}

/** How far it is [from] a place [to] where the list is now, in pixels; null when that is far. Leaves the list somewhere between. */
private suspend fun LazyListState.wayFrom(from: Spot, to: Spot, way: Int): Float? {
    val screen = layoutInfo.viewportSize.height
    val usual = layoutInfo.visibleItemsInfo.map { it.size }.average()
    if (abs(to.item - from.item) * usual > SURELY_FAR * screen) return null
    var back = 0f
    repeat(STEPS) {
        layoutInfo.visibleItemsInfo.find { it.index == from.item }?.let { return back - (it.offset + from.offset) }
        back -= scrollBy(-way * STEP * screen)
    }
    return null
}
