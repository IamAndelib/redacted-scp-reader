package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Test

/** The file's pictures are its exhibits: framed on the page, and looked at one after another, full screen. */
@OptIn(ExperimentalRoborazziApi::class)
class ExhibitTest : ScreenTest() {
    private val pictures by lazy { MadeUpPictures(ApplicationProvider.getApplicationContext()) }
    private val three = listOf(picture("wide.jpg"), picture("small.jpg"), picture("tall.jpg"))

    private fun loaded(count: Int) = screen.apply {
        waitUntil(5000) { onAllNodesWithContentDescription("Picture").fetchSemanticsNodes().size >= count }
    }

    private fun page(vararg blocks: Block) = screen.setContent {
        RedactedTheme {
            WithPictures(pictures) {
                CompositionLocalProvider(LocalExhibits provides Exhibits("SCP-0000", blocks.toList().let(::exhibitsOf))) {
                    Surface { Column(Modifier.width(360.dp)) { blocks.forEach { BlockView(it, actions()) } } }
                }
            }
        }
    }

    private fun viewer(start: Int) = screen.setContent {
        RedactedTheme { WithPictures(pictures) { PictureScreen(Exhibits("SCP-0000", three), start, pictures.loader, {}) {} } }
    }

    @Test
    fun `the bar says which exhibit of the file this is`() {
        viewer(start = 1)
        screen.onNodeWithText("SCP-0000 · EXHIBIT 2 OF 3").assertExists()
        screen.onNodeWithText("Caption of small.jpg").assertExists()
    }

    @Test
    fun `a swipe moves to the next exhibit, its caption with it`() {
        viewer(start = 1)
        screen.onNodeWithTag("exhibits").performTouchInput { swipeLeft() }
        screen.waitForIdle()
        screen.onNodeWithText("SCP-0000 · EXHIBIT 3 OF 3").assertExists()
        screen.onNodeWithText("Caption of tall.jpg").assertExists()
    }

    @Test
    fun `a picture on the page opens as its own exhibit`() {
        page(text("First."), three[0], text("Then."), three[1])
        loaded(2)
        screen.onAllNodesWithContentDescription("Picture").onLast().performClick()
        screen.onNodeWithText("SCP-0000 · EXHIBIT 2 OF 2").assertExists()
    }

    @Test
    fun `pictures in footnotes and clippings are exhibits too, in reading order`() {
        val note = picture("small.jpg")
        val clipped = picture("tall.jpg")
        val blocks = listOf(
            three[0],
            Block.Clipping(words("The Evening Lamp"), body = listOf(clipped)),
            Block.Footnotes(listOf(app.redacted.reader.model.Footnote(1, words("See"), listOf(note)))),
        )
        assertEquals(listOf(three[0], clipped, note), exhibitsOf(blocks))
    }

    @Test
    fun `the mark that says a picture opens sits at its bottom right`() {
        page(three[0])
        loaded(1)
        val picture = screen.onAllNodesWithContentDescription("Picture").onFirst().getBoundsInRoot()
        val mark = screen.onAllNodesWithTag("expand", useUnmergedTree = true).onFirst().getBoundsInRoot()
        assertEquals(10f, (picture.right - mark.right).value, 1f)
        assertEquals(10f, (picture.bottom - mark.bottom).value, 1f)
    }

    @Test
    fun `a wide picture fills its frame edge to edge, a small one sits on an even mat`() {
        page(picture("huge.jpg"), picture("small.jpg"))
        loaded(2)
        val frames = screen.onAllNodesWithTag("picture-frame").fetchSemanticsNodes().map { it.boundsInRoot }
        val shown = screen.onAllNodesWithContentDescription("Picture").fetchSemanticsNodes().map { it.boundsInRoot }
        with(screen.density) {
            assertEquals(frames[0].left, shown[0].left, 1f)
            assertEquals(frames[0].right, shown[0].right, 1f)
            assertEquals(frames[0].top, shown[0].top, 1f)
            assertEquals(12.dp.toPx(), shown[1].top - frames[1].top, 1f)
        }
    }

    private fun record(name: String) = captureScreenRoboImage("${System.getProperty("screenshots")}/$name.png")

    @Test
    fun framesPicture() {
        page(
            text("A wide picture, then a small one."),
            picture("huge.jpg"),
            picture(
                "small.jpg",
                credit = app.redacted.reader.model.PictureCredit("small.jpg", author = "Dr. Made Up", license = "CC BY-SA 3.0"),
            ),
        )
        loaded(2)
        record("exhibit-frames")
    }

    @Test
    fun viewerPicture() {
        viewer(start = 0)
        screen.waitUntil(5000) { screen.onAllNodesWithContentDescription("Picture").fetchSemanticsNodes().isNotEmpty() }
        screen.waitForIdle()
        record("exhibit-viewer")
    }

    @Test
    fun `coming back from a picture's source, the viewer is at the same exhibit`() {
        var away by mutableStateOf(false)
        screen.setContent {
            val pages = rememberSaveableStateHolder()
            RedactedTheme {
                if (away) {
                    Text("Elsewhere")
                } else {
                    pages.SaveableStateProvider("page") {
                        WithPictures(pictures) { PictureScreen(Exhibits("SCP-0000", three), 0, pictures.loader, {}) {} }
                    }
                }
            }
        }
        screen.onNodeWithTag("exhibits").performTouchInput { swipeLeft() }
        screen.onNodeWithText("SCP-0000 · EXHIBIT 2 OF 3").assertExists()
        away = true
        screen.onNodeWithText("Elsewhere").assertExists()
        away = false
        screen.onNodeWithText("SCP-0000 · EXHIBIT 2 OF 3").assertExists()
    }
}
