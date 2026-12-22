package app.redacted.reader.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlideTest : ScreenTest() {
    private val list = LazyListState()
    private lateinit var scope: CoroutineScope

    /** [count] items, each 130 dp high, on a screen of 500. */
    private fun page(count: Int) {
        screen.setContent {
            scope = rememberCoroutineScope()
            LazyColumn(Modifier.size(360.dp, 500.dp), list) { items(count) { Box(Modifier.fillMaxWidth().height(130.dp)) } }
        }
        screen.mainClock.autoAdvance = false
    }

    private fun spot() = list.firstVisibleItemIndex * 130 + (list.firstVisibleItemScrollOffset / screen.density.density).toInt()

    /** Where the page is in each frame, until it rests. */
    private fun glide(land: suspend () -> Unit): List<Int> {
        screen.runOnUiThread { scope.launch { list.glideTo(land) } }
        val seen = mutableListOf(spot())
        do {
            screen.mainClock.advanceTimeByFrame()
            seen += spot()
        } while (list.isScrollInProgress || seen.size < 4)
        return seen
    }

    private fun assertOneWay(seen: List<Int>, from: Int, to: Int) {
        assertEquals(from, seen.first())
        assertEquals(to, seen.last())
        val way = if (to > from) seen else seen.reversed()
        assertEquals("never back", way.sorted(), way)
        assertTrue("moves in ${seen.size} frames", seen.size in 15..45)
    }

    @Test
    fun `a long way takes no longer, there and back`() {
        page(400)
        val end = 400 * 130 - 500
        val there = glide { list.goToEnd() }
        assertOneWay(there, 0, end)
        assertTrue("the beginning is seen", there.count { it in 1..750 } > 5)
        assertTrue("and the end", there.count { it in end - 750 until end } > 5)
        assertOneWay(glide { list.scrollToItem(0) }, end, 0)
    }

    @Test
    fun `a short way is seen whole`() {
        page(12)
        val end = 12 * 130 - 500
        val there = glide { list.goToEnd() }
        assertOneWay(there, 0, end)
        assertTrue("a leap on the way: $there", there.zipWithNext { a, b -> b - a }.max() < 200)
        assertOneWay(glide { list.scrollToItem(3, 0) }, end, 390)
    }

    @Test
    fun `no way at all is no motion`() {
        page(12)
        screen.runOnUiThread { scope.launch { list.glideTo { list.scrollToItem(0) } } }
        screen.mainClock.advanceTimeByFrame()
        assertFalse(list.isScrollInProgress)
        assertEquals(0, spot())
    }

    @Test
    fun `a high last item near by is no long way`() {
        screen.setContent {
            scope = rememberCoroutineScope()
            LazyColumn(Modifier.size(360.dp, 500.dp), list) {
                items(8) { Box(Modifier.fillMaxWidth().height(40.dp)) }
                item { Box(Modifier.fillMaxWidth().height(900.dp)) }
            }
        }
        screen.mainClock.autoAdvance = false
        fun top() = list.layoutInfo.visibleItemsInfo.first().let { if (it.index == 8) 320 * screen.density.density - it.offset else it.index * 40 * screen.density.density - it.offset }
        screen.runOnUiThread { scope.launch { list.glideTo { list.goToEnd() } } }
        val seen = mutableListOf(top())
        do {
            screen.mainClock.advanceTimeByFrame()
            seen += top()
        } while (list.isScrollInProgress || seen.size < 4)
        assertEquals("never back", seen.sorted(), seen)
        assertEquals(720f, seen.last() / screen.density.density, 1f)
    }
}
