package app.redacted.reader.original

import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import android.webkit.WebResourceRequest
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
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

    private fun show(url: String = "https://scpwiki.com/scp-0000") = screen.setContent {
        RedactedTheme { OriginalScreen(url, "Original · SCP-0000", hint = "The lamp hums", onClose = { closed++ }) }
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
}
