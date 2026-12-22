package app.redacted.reader.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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

/** The two ends of a page. */
internal enum class Edge { TOP, END }

/** Whether the page's top and its end are near, by how far they are from the screen in pixels. */
internal class Edges(private val near: Int) {
    var top by mutableStateOf(true)
        private set
    var end by mutableStateOf(false)
        private set

    /** The button at the lowest place. */
    val lowest: Edge? get() = if (!end) Edge.END else Edge.TOP.takeIf { !top }

    private var travel by mutableStateOf<Any?>(null)

    /** While the page moves by itself, the buttons stay as they were. */
    val travels: Boolean get() = travel != null

    /** Moves the page of [list] by [go]. It can take over from one that is still on its way. */
    suspend fun travel(list: LazyListState, go: suspend () -> Unit) {
        val mine = Any()
        travel = mine
        try {
            go()
        } finally {
            if (travel === mine) {
                travel = null
                look(list.layoutInfo)
            }
        }
    }

    /** The heights of the first items as last seen: the list only knows those on the screen. */
    private val heights = mutableMapOf<Int, Int>()

    fun look(page: LazyListLayoutInfo) {
        if (travels) return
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

/**
 * To the top and to the end of the page. One that would lead nowhere goes, and the other then has the lowest place. They
 * change over where they stand, so none of them moves.
 */
@Composable
internal fun EdgeButtons(edges: Edges, onTop: () -> Unit, onEnd: () -> Unit, modifier: Modifier = Modifier) = Column(modifier) {
    val up = @Composable { EdgeButton(Glyphs.UP, stringResource(R.string.to_top), onTop) }
    val down = @Composable { EdgeButton(Glyphs.DOWN, stringResource(R.string.to_end), onEnd) }
    // Its room stays, so the lower one does too.
    Crossfade(!edges.top && !edges.end, Modifier.size(48.dp), label = "upper") { if (it) up() }
    Crossfade(edges.lowest, Modifier.padding(top = 12.dp).size(48.dp), label = "lowest") {
        when (it) {
            Edge.TOP -> up()
            Edge.END -> down()
            null -> Unit
        }
    }
}

@Composable
private fun EdgeButton(glyph: String, label: String, onClick: () -> Unit) {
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
