package app.redacted.reader.reader

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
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
                place.follow()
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
    fun `text set anew keeps its place in every picture, also when its paragraph gets lower or higher`() {
        val place = ReadingPlace(Place(5, 0.5f))
        var tall by mutableStateOf(200.dp)
        // Where the top of each row is drawn, in each picture.
        val drawn = mutableListOf<Map<Int, Int>>()
        // The clock is moved by hand, one picture at a time.
        screen.mainClock.autoAdvance = false
        screen.setContent {
            val watched = Modifier.fillMaxSize().drawnAt(place).drawBehind {
                val off = place.drawnOff(size.width.toInt())
                drawn += place.list.layoutInfo.visibleItemsInfo.associate { it.index to it.offset + off }
            }
            LazyColumn(watched, state = place.list) { items(40) { Text("Row $it", Modifier.height(tall)) } }
            LaunchedEffect(Unit) { place.follow() }
        }
        fun pictures() = repeat(8) {
            screen.mainClock.advanceTimeByFrame()
            screen.onRoot().captureToImage()
        }
        pictures()
        var type = 0
        for (height in listOf(200.dp, 300.dp, 180.dp, 260.dp)) {
            drawn.clear()
            screen.runOnUiThread {
                place.type = ++type
                tall = height
            }
            pictures()
            val half = with(screen.density) { -height.roundToPx() / 2 }
            assertTrue("it was drawn", drawn.isNotEmpty())
            assertEquals("$height: $drawn", setOf(half), drawn.map { it[5] }.toSet())
        }
    }
}
