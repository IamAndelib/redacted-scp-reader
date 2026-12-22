package app.redacted.reader.reader

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.redacted.reader.model.Block
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull

/** The key of the list's last item, which closes the file. */
internal const val END = "end"

/** Tells [onReached] where the reader is whenever the page comes to rest, and when they leave it. */
@Composable
internal fun KeepsPlace(place: ReadingPlace, titles: Int, folds: Folds, rows: List<PageRow>, onReached: (ReachedPlace) -> Unit) {
    val now by rememberUpdatedState(rows)
    val onReachedNow by rememberUpdatedState(onReached)
    // A page that only comes back on the screen says nothing new: the file can have been read on elsewhere since.
    var told by rememberSaveable { mutableStateOf("") }
    val tell = { spot: ReachedPlace ->
        if (told != "$spot") {
            told = "$spot"
            onReachedNow(spot)
        }
    }
    LaunchedEffect(place, folds) {
        snapshotFlow { if (place.list.isScrollInProgress) null else spotAt(place, titles, folds, now) }
            .filterNotNull().distinctUntilChanged().collect(tell)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { spotAt(place, titles, folds, now)?.let(tell) }
}

/** Null until the page is laid out. */
private fun spotAt(place: ReadingPlace, titles: Int, folds: Folds, rows: List<PageRow>): ReachedPlace? {
    if (place.list.layoutInfo.visibleItemsInfo.isEmpty()) return null
    val (item, part) = place.here
    val row = rows.getOrNull(item - titles)
    val isAtEnd = place.list.showsEnd()
    return when {
        item < titles || row == null -> ReachedPlace(emptyList(), 0f, folds.saved(), isAtEnd)

        row is BlockRow -> ReachedPlace(
            if (row.block is Block.Tabs) row.path + folds.tab(row.path) else row.path,
            part,
            folds.saved(),
            isAtEnd,
        )

        // The foot of a fold: what comes after it is next.
        else -> ReachedPlace(rows.drop(item - titles).firstOrNull { it is BlockRow }?.path.orEmpty(), 0f, folds.saved(), isAtEnd)
    }
}

/**
 * Whether what closes the file has reached the middle of the screen, or can't come higher. While it only shows below the
 * last lines, those are still being read.
 */
private fun LazyListState.showsEnd(): Boolean {
    val end = layoutInfo.visibleItemsInfo.lastOrNull()?.takeIf { it.key == END } ?: return false
    return !canScrollForward || end.offset < layoutInfo.viewportEndOffset / 2
}

/** The item of the list where the reader goes on, when [titles] items stand above the [rows]. */
internal fun Resume.placeIn(rows: List<PageRow>, titles: Int): Place {
    val at = rows.rowOf(path)
    // A block that isn't drawn by itself is near the one before it.
    if (at < 0) return Place(rows.indexOfLast { it.path.first() <= path.first() }.coerceAtLeast(0) + titles, 0f)
    val row = rows[at] as BlockRow
    val isWhole = row.path == path || (row.block is Block.Tabs && row.path == path.dropLast(1))
    return Place(at + titles, if (isWhole) part else 0f)
}
