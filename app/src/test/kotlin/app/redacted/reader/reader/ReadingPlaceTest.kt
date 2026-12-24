package app.redacted.reader.reader

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingPlaceTest : ScreenTest() {
    @Test
    fun `a finger on the page as it comes back doesn't stop the following of the place`() {
        val place = ReadingPlace(Place(5, 0.5f))
        val lift = CompletableDeferred<Unit>()
        lateinit var scope: CoroutineScope
        screen.setContent {
            scope = rememberCoroutineScope()
            LazyColumn(Modifier.fillMaxSize(), state = place.list) {
                items(40) { Text("Row $it", Modifier.height(200.dp)) }
            }
            LaunchedEffect(Unit) {
                // The finger holds the list from the first frame on, as a drag does.
                launch { place.list.scroll(MutatePriority.UserInput) { lift.await() } }
                place.follow { Unit }
            }
        }
        screen.waitForIdle()
        lift.complete(Unit)
        screen.waitForIdle()
        screen.runOnIdle { scope.launch { place.list.scrollToItem(20) } }
        screen.waitForIdle()
        assertEquals(20, place.here.index)
    }

    @Test
    fun `text set anew keeps its place in every frame, it doesn't jump to the top and back`() {
        val place = ReadingPlace(Place(5, 0.5f))
        var type by mutableIntStateOf(0)
        var tall by mutableStateOf(200.dp)
        val seen = mutableListOf<Pair<Int, Int>>()
        // The watching below never ends: the clock is moved by hand.
        screen.mainClock.autoAdvance = false
        screen.setContent {
            LazyColumn(Modifier.fillMaxSize(), state = place.list) {
                items(40) { Text("Row $it", Modifier.height(tall)) }
            }
            LaunchedEffect(Unit) { place.follow { type } }
            LaunchedEffect(Unit) {
                while (true) withFrameNanos { seen += place.list.firstVisibleItemIndex to place.list.firstVisibleItemScrollOffset }
            }
        }
        repeat(10) { screen.mainClock.advanceTimeByFrame() }
        val rest = place.list.firstVisibleItemIndex to place.list.firstVisibleItemScrollOffset
        assertTrue("half of a row is above the top: $rest", rest.first == 5 && rest.second > 0)

        // Another alignment: other lines, the same height.
        seen.clear()
        screen.runOnUiThread { type = 1 }
        repeat(10) { screen.mainClock.advanceTimeByFrame() }
        assertEquals(setOf(rest), seen.toSet())

        // A larger size: the same half of the same row, without a visit to its top.
        seen.clear()
        screen.runOnUiThread {
            type = 2
            tall = 300.dp
        }
        repeat(10) { screen.mainClock.advanceTimeByFrame() }
        assertEquals(5 to rest.second * 3 / 2, seen.last())
        assertTrue("never back at the top: $seen", seen.all { it.second >= rest.second })
    }
}
