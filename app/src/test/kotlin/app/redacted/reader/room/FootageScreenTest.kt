package app.redacted.reader.room

import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import androidx.lifecycle.Lifecycle
import android.webkit.WebView
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf

/** An outside feed in the viewing room: asked for first, played without cookies, and its page never goes elsewhere. */
class FootageScreenTest : ScreenTest() {
    private fun web(view: View = screen.activity.window.decorView): WebView? =
        view as? WebView ?: (view as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { web(group.getChildAt(it)) } }

    private fun room() = screen.setContent {
        RedactedTheme { FootageScreen(Block.Video.YOUTUBE, "abcDEF12_-x", "SCP-0000 · YOUTUBE", {}) {} }
    }

    @Test
    fun `it asks before the feed loads, then plays it without cookies`() {
        room()
        screen.onNodeWithText("SCP-0000 · YOUTUBE").assertExists()
        assertTrue(web() == null)
        screen.onNodeWithText("Play").performClick()
        screen.waitForIdle()
        val loaded = shadowOf(web()).lastLoadDataWithBaseURL
        assertTrue(loaded.data, loaded.data.contains("https://www.youtube-nocookie.com/embed/abcDEF12_-x?"))
        assertTrue(loaded.data, loaded.data.contains("enablejsapi=1"))
        // Not 100vh: a web view first laid out with no height reads it as 0, and the video plays unseen.
        assertTrue(loaded.data, loaded.data.contains("height:56.25vw"))
        // With overflow:hidden on the page, Chromium drew nothing of the player's frame: the video played unseen.
        assertFalse(loaded.data, loaded.data.contains("overflow"))
    }

    @Test
    fun `a crashed player says the feed is lost, and the app goes on`() {
        room()
        screen.onNodeWithText("Play").performClick()
        screen.waitForIdle()
        val view = web()!!
        val gone = object : RenderProcessGoneDetail() {
            override fun didCrash() = true
            override fun rendererPriorityAtExit() = 0
        }
        screen.runOnUiThread { assertTrue(shadowOf(view).webViewClient.onRenderProcessGone(view, gone)) }
        screen.onNodeWithText("FEED LOST").assertExists()
    }

    @Test
    fun `the recording pauses when the app leaves the screen`() {
        room()
        screen.onNodeWithText("Play").performClick()
        screen.waitForIdle()
        val view = web()!!
        screen.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        screen.waitForIdle()
        assertTrue(shadowOf(view).wasOnPauseCalled())
    }

    @Test
    fun `the feed's page never goes elsewhere, the player in it does as it does`() {
        room()
        screen.onNodeWithText("Play").performClick()
        screen.waitForIdle()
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
