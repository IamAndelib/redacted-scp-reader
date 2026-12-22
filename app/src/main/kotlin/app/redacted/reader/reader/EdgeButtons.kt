package app.redacted.reader.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.redacted.reader.R
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs

/** This near to an end of the page, a button to it would hardly move anything. */
private val NEAR = 120.dp

/** Whether the page's top and its end are near, by how far they are from the screen in pixels. */
internal class Edges(private val near: Int) {
    var top by mutableStateOf(true)
        private set
    var end by mutableStateOf(false)
        private set

    /** The heights of the first items, kept once seen: the list only knows those on the screen. */
    private val heights = mutableMapOf<Int, Int>()

    fun look(page: LazyListLayoutInfo) {
        val seen = page.visibleItemsInfo
        val first = seen.firstOrNull() ?: return
        seen.forEach { if (it.index < FEW) heights[it.index] = it.size }
        val above = (0 until first.index).sumOf { heights[it]?.toLong() ?: Int.MAX_VALUE.toLong() } - first.offset
        top = above <= near
        val last = seen.last()
        end = last.index == page.totalItemsCount - 1 &&
            last.offset + last.size - (page.viewportEndOffset - page.afterContentPadding) <= near
    }

    private companion object {
        const val FEW = 20
    }
}

@Composable
internal fun rememberEdges(list: LazyListState): Edges {
    val near = with(LocalDensity.current) { NEAR.roundToPx() }
    val edges = remember(near) { Edges(near) }
    LaunchedEffect(edges, list) { snapshotFlow { list.layoutInfo }.collect(edges::look) }
    return edges
}

/** The buttons over the page's lower edge: back from a jump in the middle, and at the side to the page's top and end. */
@Composable
internal fun OverPage(
    canGoBack: Boolean,
    edges: Edges,
    offersEdges: Boolean,
    onBacktrack: () -> Unit,
    onTop: () -> Unit,
    onEnd: () -> Unit,
) = Box(Modifier.fillMaxWidth()) {
    // The room at both sides keeps it clear of the round buttons.
    AnimatedVisibility(canGoBack, Modifier.align(Alignment.BottomCenter).padding(horizontal = 64.dp), enter = fadeIn(), exit = fadeOut()) {
        BacktrackButton(onBacktrack)
    }
    AnimatedVisibility(offersEdges, Modifier.align(Alignment.BottomEnd), enter = fadeIn(), exit = fadeOut()) {
        EdgeButtons(edges, onTop, onEnd, Modifier.padding(end = 16.dp, bottom = 12.dp))
    }
}

/** To the top and to the end of the page. Each keeps its place when the other goes, and goes where it would lead nowhere. */
@Composable
internal fun EdgeButtons(edges: Edges, onTop: () -> Unit, onEnd: () -> Unit, modifier: Modifier = Modifier) =
    Column(modifier, Arrangement.spacedBy(12.dp)) {
        EdgeButton(!edges.top, Glyphs.UP, stringResource(R.string.to_top), onTop)
        EdgeButton(!edges.end, Glyphs.DOWN, stringResource(R.string.to_end), onEnd)
    }

@Composable
private fun EdgeButton(shown: Boolean, glyph: String, label: String, onClick: () -> Unit) = Box(Modifier.size(48.dp)) {
    AnimatedVisibility(shown, enter = fadeIn(), exit = fadeOut()) {
        val colors = MaterialTheme.colorScheme
        Surface(
            onClick,
            Modifier.size(48.dp),
            shape = CircleShape,
            color = colors.surfaceContainer,
            contentColor = colors.primary,
            shadowElevation = 3.dp,
            border = BorderStroke(1.dp, colors.outline),
        ) { Box(contentAlignment = Alignment.Center) { Glyph(glyph, label, size = 26.dp) } }
    }
}

/** To the very end of the last item, which can be higher than the screen. */
internal suspend fun LazyListState.goToEnd() {
    scrollToItem((layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
    scrollBy(FAR)
}

/** More than any end of a file is high. */
private const val FAR = 100_000f
