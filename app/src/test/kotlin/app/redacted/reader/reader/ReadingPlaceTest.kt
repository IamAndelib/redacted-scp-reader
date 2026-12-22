package app.redacted.reader.reader

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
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
}
