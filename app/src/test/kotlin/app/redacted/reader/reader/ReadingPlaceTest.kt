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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingPlaceTest : ScreenTest() {
    private lateinit var scope: CoroutineScope

    @Test
    fun `a finger on the page as it comes back doesn't stop the following of the place`() {
        val place = ReadingPlace(Place(5, 0.5f))
        val lift = CompletableDeferred<Unit>()
        screen.setContent {
            scope = rememberCoroutineScope()
            LazyColumn(Modifier.fillMaxSize().drawnAt(place), state = place.list) {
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

    /** A page of 40 rows as high as [tall] says, whose clock is moved by hand, one picture at a time. */
    private fun rows(place: ReadingPlace, tall: () -> Dp, onDraw: (Map<Int, Int>) -> Unit = {}): () -> Unit {
        screen.mainClock.autoAdvance = false
        screen.setContent {
            scope = rememberCoroutineScope()
            val watched = Modifier.fillMaxSize().drawnAt(place).drawBehind {
                val off = place.drawnOff(size.width.toInt())
                onDraw(place.list.layoutInfo.visibleItemsInfo.associate { it.index to it.offset + off })
            }
            LazyColumn(watched, state = place.list) { items(40) { Text("Row $it", Modifier.height(tall())) } }
            LaunchedEffect(Unit) { place.follow() }
        }
        return {
            screen.mainClock.advanceTimeByFrame()
            screen.onRoot().captureToImage()
        }
    }

    @Test
    fun `text set anew keeps its place in every picture, also when its paragraph gets lower or higher`() {
        val place = ReadingPlace(Place(5, 0.5f))
        var tall by mutableStateOf(200.dp)
        // Where the top of each row is drawn, in each picture.
        val drawn = mutableListOf<Map<Int, Int>>()
        val picture = rows(place, { tall }) { drawn += it }
        repeat(8) { picture() }
        for ((type, height) in listOf(200.dp, 300.dp, 180.dp, 260.dp).withIndex()) {
            drawn.clear()
            screen.runOnUiThread {
                place.type = type
                tall = height
            }
            repeat(8) { picture() }
            val half = with(screen.density) { -height.roundToPx() / 2 }
            assertTrue("it was drawn", drawn.isNotEmpty())
            assertEquals("$height: $drawn", setOf(half), drawn.map { it[5] }.toSet())
        }
    }

    @Test
    fun `a paragraph that gets so low that it leaves the screen comes back`() {
        val place = ReadingPlace(Place(5, 0.8f))
        var tall by mutableStateOf(400.dp)
        val picture = rows(place, { tall })
        repeat(8) { picture() }
        screen.runOnUiThread {
            place.type = 1
            tall = 100.dp
        }
        repeat(12) { picture() }
        assertEquals(Place(5, 0.8f), place.here)
        assertEquals(with(screen.density) { 80.dp.roundToPx() }, place.list.firstVisibleItemScrollOffset)
    }

    @Test
    fun `a jump while the text is being set anew is not taken back`() {
        val place = ReadingPlace(Place(5, 0.5f))
        var tall by mutableStateOf(200.dp)
        val picture = rows(place, { tall })
        repeat(8) { picture() }
        screen.runOnUiThread {
            place.type = 1
            tall = 300.dp
        }
        picture()
        screen.runOnUiThread { scope.launch { place.goTo(Place(20, 0f)) } }
        repeat(8) { picture() }
        assertEquals(Place(20, 0f), place.here)
        assertEquals(20, place.list.firstVisibleItemIndex)
    }

    @Test
    fun `a slider that goes there and back leaves the place where it was`() {
        val place = ReadingPlace(Place(5, 0.5f))
        var tall by mutableStateOf(200.dp)
        val picture = rows(place, { tall })
        repeat(8) { picture() }
        for (height in listOf(300, 200, 300, 120, 300)) {
            screen.runOnUiThread {
                place.type = height
                tall = height.dp
            }
            picture()
        }
        repeat(8) { picture() }
        assertEquals(5, place.here.index)
        assertEquals(0.5f, place.here.part, 0.01f)
    }
}
