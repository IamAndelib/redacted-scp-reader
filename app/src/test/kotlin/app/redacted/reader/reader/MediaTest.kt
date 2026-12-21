package app.redacted.reader.reader

import org.junit.Assert.assertFalse
import android.webkit.WebResourceRequest
import android.net.Uri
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

class MediaTest : ScreenTest() {
    private val pictures by lazy { MadeUpPictures(screen.activity) }

    private fun web(view: View = screen.activity.window.decorView): WebView? =
        view as? WebView ?: (view as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { web(group.getChildAt(it)) } }

    private fun page(vararg blocks: Block) {
        var settings by mutableStateOf(ReaderSettings())
        screen.setContent {
            RedactedTheme {
                WithPictures(pictures) {
                    ReadingPage("SCP-0000", ReaderState.Shown(Article("scp-0000", "SCP-0000", "https://scpwiki.com/scp-0000", blocks = blocks.toList())), settings, { settings = it(settings) }, {}, {}, {}, {}, {})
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
    fun `a video asks, then plays inside the page without cookies`() {
        page(Block.Video(Block.Video.YOUTUBE, "abcDEF12_-x"))
        screen.onNodeWithText("EXTERNAL FEED · YOUTUBE").assertIsDisplayed()
        screen.onNodeWithText("Relayed from outside the archive. The relay notes each viewing.").assertIsDisplayed()
        assertTrue(web() == null)
        screen.onNodeWithText("Play").performClick()
        screen.waitForIdle()
        screen.onNodeWithText("The relay notes", substring = true).assertDoesNotExist()
        val loaded = shadowOf(web()).lastLoadDataWithBaseURL
        assertTrue(loaded.data, loaded.data.contains("https://www.youtube-nocookie.com/embed/abcDEF12_-x"))
    }

    @Test
    fun `the video's page never goes elsewhere, the player in it does as it does`() {
        page(Block.Video(Block.Video.YOUTUBE, "abcDEF12_-x"))
        screen.onNodeWithText("Play").performClick()
        screen.waitForIdle()
        screen.onNodeWithText("The relay notes", substring = true).assertDoesNotExist()
        val view = web()!!
        val client = shadowOf(view).webViewClient
        fun request(url: String, page: Boolean) = object : WebResourceRequest {
            override fun getUrl(): Uri = Uri.parse(url)
            override fun isForMainFrame() = page
            override fun isRedirect() = false
            override fun hasGesture() = true
            override fun getMethod() = "GET"
            override fun getRequestHeaders() = emptyMap<String, String>()
        }
        // "Watch on YouTube" would take the whole page there, where cookies are set.
        assertTrue(client.shouldOverrideUrlLoading(view, request("https://www.youtube.com/watch?v=abcDEF12_-x", page = true)))
        assertTrue(client.shouldOverrideUrlLoading(view, request("intent://x#Intent;end", page = true)))
        assertFalse(client.shouldOverrideUrlLoading(view, request("https://www.youtube-nocookie.com/embed/abcDEF12_-x?autoplay=1", page = false)))
    }
}
