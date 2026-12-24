package app.redacted.reader.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import kotlinx.coroutines.runBlocking
import org.junit.Test

class PageDialogTest : ScreenTest() {
    @Test
    fun `what fills the screen stays open when the page under it moves its card away, as turning the phone can`() {
        val list = LazyListState()
        screen.setContent {
            LazyColumn(state = list) {
                items(60) { i ->
                    Box(Modifier.height(200.dp)) { if (i == 0) PageDialog({}, Color.Black) { Text("The lamp, enlarged") } }
                }
            }
        }
        screen.onNodeWithText("The lamp, enlarged").assertIsDisplayed()
        screen.runOnIdle { runBlocking { list.scrollToItem(40) } }
        screen.waitForIdle()
        screen.onNodeWithText("The lamp, enlarged").assertIsDisplayed()
    }
}
