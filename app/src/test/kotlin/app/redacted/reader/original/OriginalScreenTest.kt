package app.redacted.reader.original

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import android.webkit.WebResourceRequest
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import org.junit.Assert.assertTrue
import android.webkit.RenderProcessGoneDetail
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.Shadows.shadowOf

class OriginalScreenTest : ScreenTest() {
    private var closed = 0
    private val opened = mutableListOf<String>()

    private fun show(url: String = "https://scpwiki.com/scp-0000", hints: List<String> = listOf("The lamp hums"), hint: String? = hints.firstOrNull()) = screen.setContent {
        RedactedTheme { OriginalScreen(url, "Original · SCP-0000", hint, hints, onFile = { opened += it }, onClose = { closed++ }) }
    }

    private fun web(view: View = screen.activity.window.decorView): WebView? =
        view as? WebView ?: (view as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { web(group.getChildAt(it)) } }

    @Test
    fun `the original opens inside the app, under a bar that names it and its site`() {
        show()
        screen.onNodeWithText("Original · SCP-0000").assertIsDisplayed()
        screen.onNodeWithText("scpwiki.com").assertIsDisplayed()
        assertEquals("https://scpwiki.com/scp-0000", shadowOf(web()).lastLoadedUrl)
    }

    @Test
    fun `the cross closes it`() {
        show()
        screen.onNodeWithContentDescription("Close").performClick()
        assertEquals(1, closed)
    }

    @Test
    fun `pages never reach the phone's files`() {
        show()
        val settings = web()!!.settings
        assertEquals(false, settings.allowFileAccess)
        assertEquals(false, settings.allowContentAccess)
    }

    private fun request(url: String, page: Boolean = false) = object : WebResourceRequest {
        override fun getUrl(): Uri = Uri.parse(url)
        override fun isForMainFrame() = page
        override fun isRedirect() = false
        override fun hasGesture() = false
        override fun getMethod() = "GET"
        override fun getRequestHeaders() = emptyMap<String, String>()
    }

    @Test
    fun `on the wiki's page nobody else is asked for anything, from the first moment`() {
        show()
        val guard = shadowOf(web()).webViewClient
        val view = web()!!
        // Before the page has said it started: the wiki's page is being opened.
        assertNotNull(guard.shouldInterceptRequest(view, request("https://tracker.example.org/pixel.gif")))
        assertNull(guard.shouldInterceptRequest(view, request("https://scp-wiki.wdfiles.com/local--files/a.png")))
        // A page elsewhere is that page's business, from its own first request on.
        assertNull(guard.shouldInterceptRequest(view, request("https://example.org/", page = true)))
        assertNull(guard.shouldInterceptRequest(view, request("https://cdn.example.org/a.js")))
        assertNull(guard.shouldInterceptRequest(view, request("https://scpwiki.com/scp-0001", page = true)))
        assertNotNull(guard.shouldInterceptRequest(view, request("https://cdn.example.org/a.js")))
    }

    @Test
    fun `it opens on the part alone, and the switch shows the whole page`() {
        show()
        screen.onNodeWithText("Fragment").assertIsSelected()
        screen.onNodeWithText("Source").assertIsNotSelected().performClick()
        screen.onNodeWithText("Source").assertIsSelected()
    }

    @Test
    fun `the arrows go through the file's withheld parts`() {
        show(hints = listOf("One", "Two", "Three"), hint = "Two")
        screen.onNodeWithText("2 / 3").assertIsDisplayed()
        screen.onNodeWithContentDescription("Next withheld part").performClick()
        screen.onNodeWithText("3 / 3").assertIsDisplayed()
        screen.onNodeWithContentDescription("Next withheld part").assertIsNotEnabled()
        screen.onNodeWithContentDescription("Previous withheld part").performClick()
        screen.onNodeWithContentDescription("Previous withheld part").performClick()
        screen.onNodeWithText("1 / 3").assertIsDisplayed()
    }

    @Test
    fun `a page opened without a part has no switch`() {
        show(hints = emptyList())
        screen.onNodeWithText("Fragment").assertDoesNotExist()
    }

    @Test
    fun `a link to a file inside the original opens it in the reader`() {
        show()
        val view = web()!!
        assertEquals(true, shadowOf(view).webViewClient.shouldOverrideUrlLoading(view, request("https://scpwiki.com/scp-173", page = true)))
        assertEquals(listOf("scp-173"), opened)
    }

    @Test
    fun `pictures linked by http on an https page are fetched over https, never left out`() {
        show()
        // Compatibility mode lets the web view upgrade them; the app's network rules still refuse anything unencrypted.
        assertEquals(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE, web()!!.settings.mixedContentMode)
    }

    @Test
    fun `a page opened by http opens over https`() {
        show("http://example.org/notes")
        assertEquals("https://example.org/notes", shadowOf(web()).lastLoadedUrl)
    }

    @Test
    fun `an http link to a file still opens it in the reader`() {
        show()
        val view = web()!!
        assertEquals(true, shadowOf(view).webViewClient.shouldOverrideUrlLoading(view, request("http://scpwiki.com/scp-173", page = true)))
        assertEquals(listOf("scp-173"), opened)
    }

    @Test
    fun `an http link inside a page goes to its https address`() {
        show()
        val view = web()!!
        assertEquals(true, shadowOf(view).webViewClient.shouldOverrideUrlLoading(view, request("http://example.org/notes", page = true)))
        assertEquals("https://example.org/notes", shadowOf(view).lastLoadedUrl)
    }

    @Test
    fun `a crashed page says so, the app goes on, and trying again opens a new page`() {
        show()
        val view = web()!!
        val gone = object : RenderProcessGoneDetail() {
            override fun didCrash() = true
            override fun rendererPriorityAtExit() = 0
        }
        screen.runOnUiThread { assertTrue(shadowOf(view).webViewClient.onRenderProcessGone(view, gone)) }
        screen.onNodeWithText("Retry").assertExists().performClick()
        screen.waitForIdle()
        assertTrue("a new web view", web() !== view)
        assertEquals("https://scpwiki.com/scp-0000", shadowOf(web()).lastLoadedUrl)
    }
}
