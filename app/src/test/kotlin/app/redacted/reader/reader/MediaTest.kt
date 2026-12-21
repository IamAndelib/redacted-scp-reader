package app.redacted.reader.reader

import org.junit.Assert.assertFalse
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.Footnote
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Span
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.compose.ui.test.onNodeWithContentDescription
import app.redacted.reader.room.FootageScreen
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst

class MediaTest : ScreenTest() {
    private val pictures by lazy { MadeUpPictures(screen.activity) }

    private fun web(view: View = screen.activity.window.decorView): WebView? =
        view as? WebView ?: (view as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { web(group.getChildAt(it)) } }

    private fun page(vararg blocks: Block, onVideo: (Block.Video, String) -> Unit = { _, _ -> }) {
        var settings by mutableStateOf(ReaderSettings())
        screen.setContent {
            RedactedTheme {
                WithPictures(pictures) {
                    ReadingPage("SCP-0000", ReaderState.Shown(Article("scp-0000", "SCP-0000", "https://scpwiki.com/scp-0000", blocks = blocks.toList())), settings, { settings = it(settings) }, {}, {}, {}, {}, {}, onVideo = onVideo)
                }
            }
        }
    }

    private fun sound(url: String) = Block.Paragraph(listOf(Span.Text("Hear "), Span.Link(url, words("the tape")), Span.Text(".")))

    @Test
    fun `a footnote that is a picture shows it`() {
        screen.setContent {
            RedactedTheme { WithPictures(pictures) { Column { FootnoteList(Block.Footnotes(listOf(Footnote(4, emptyList(), listOf(picture("wide.jpg"))))), actions()) } } }
        }
        screen.onNodeWithText("Footnotes").performClick()
        screen.waitUntil(5000) { screen.onAllNodesWithContentDescription("Picture").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a sound from the wiki plays in the page, without leaving it`() {
        page(sound("https://scp-wiki.wdfiles.com/local--files/scp-0000/hum.mp3"))
        screen.onNodeWithText("Hear", substring = true).performFirstLinkClick()
        screen.onNodeWithText("hum.mp3").assertIsDisplayed()
    }

    @Test
    fun `a sound from elsewhere asks first`() {
        page(sound("https://sounds.example.org/hum.mp3"))
        screen.onNodeWithText("Hear", substring = true).performFirstLinkClick()
        screen.onNodeWithText("EXTERNAL FEED · SOUNDS.EXAMPLE.ORG").assertIsDisplayed()
        screen.onNodeWithText("Relayed from outside the archive. The relay notes each playback.").assertIsDisplayed()
        screen.onNodeWithText("hum.mp3").assertDoesNotExist()
        screen.onNodeWithText("Play").performClick()
        screen.onNodeWithText("hum.mp3").assertIsDisplayed()
    }

    @Test
    fun `a video's card says where it plays from, and a tap opens the viewing room`() {
        var opened: Pair<Block.Video, String>? = null
        val video = Block.Video(Block.Video.YOUTUBE, "abcDEF12_-x")
        page(video, onVideo = { v, name -> opened = v to name })
        screen.onNodeWithText("Relayed from outside the archive. The relay notes each viewing.").assertIsDisplayed()
        assertTrue(web() == null)
        screen.onNodeWithText("EXTERNAL FEED · YOUTUBE").performClick()
        assertEquals(video to "SCP-0000 · YOUTUBE", opened)
    }

    @Test
    fun `closing the room returns to the same place in the file`() {
        val blocks = listOf(*Array(30) { text("Line $it of the report.") }, Block.Video(Block.Video.YOUTUBE, "abcDEF12_-x"), text("After the tape."))
        screen.setContent {
            val nav = rememberNavController()
            RedactedTheme {
                NavHost(nav, startDestination = "file") {
                    composable("file") {
                        ReadingPage("SCP-0000", ReaderState.Shown(Article("scp-0000", "SCP-0000", "https://scpwiki.com/scp-0000", blocks = blocks)), ReaderSettings(), {}, {}, {}, {}, {}, {}, onVideo = { _, _ -> nav.navigate("room") })
                    }
                    composable("room") { FootageScreen(Block.Video.YOUTUBE, "abcDEF12_-x", "SCP-0000 · YOUTUBE", {}) { nav.popBackStack() } }
                }
            }
        }
        screen.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("EXTERNAL FEED · YOUTUBE"))
        val before = screen.onNodeWithText("EXTERNAL FEED · YOUTUBE").getUnclippedBoundsInRoot().top
        screen.onNodeWithText("EXTERNAL FEED · YOUTUBE").performClick()
        screen.onNodeWithText("SCP-0000 · YOUTUBE").assertIsDisplayed()
        screen.onNodeWithContentDescription("Close").performClick()
        screen.waitForIdle()
        assertEquals(before, screen.onNodeWithText("EXTERNAL FEED · YOUTUBE").getUnclippedBoundsInRoot().top)
    }
}
