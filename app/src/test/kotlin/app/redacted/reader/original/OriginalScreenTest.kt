package app.redacted.reader.original

import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.TestWebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient.ERROR_HOST_LOOKUP
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf

class OriginalScreenTest : ScreenTest() {
    private var closed = 0
    private val opened = mutableListOf<String>()
    private val shown = mutableListOf<String>()

    private fun show(
        url: String = "https://scpwiki.com/scp-0000",
        hints: List<String> = listOf("The lamp hums"),
        hint: String? = hints.firstOrNull(),
    ) = screen.setContent {
        RedactedTheme { OriginalScreen(url, "Original · SCP-0000", hint, hints, onFile = { opened += it }, onShown = { shown += it }, onClose = { closed++ }) }
    }

    private fun web(view: View = screen.activity.window.decorView): WebView? = view as? WebView
        ?: (view as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { web(group.getChildAt(it)) } }

    @Test
    fun `the original opens inside the app, under a bar that names it and its site`() {
        show()
        screen.onNodeWithText("Original · SCP-0000").assertIsDisplayed()
        screen.onNodeWithText("scpwiki.com").assertIsDisplayed()
        assertEquals("https://scpwiki.com/scp-0000", shadowOf(web()).lastLoadedUrl)
    }

    @Test
    fun `a slow page stays covered until it has drawn something, however long that takes`() {
        show(hints = emptyList())
        fun answer(drawn: Boolean) = screen.runOnUiThread { shadowOf(web()).lastEvaluatedJavascriptCallback?.onReceiveValue("$drawn") }
        screen.mainClock.advanceTimeBy(11_000)
        screen.onNodeWithText("DECLASSIFYING…").assertIsDisplayed()
        answer(drawn = false)
        screen.mainClock.advanceTimeBy(1_000)
        screen.onNodeWithText("DECLASSIFYING…").assertIsDisplayed()
        answer(drawn = true)
        screen.mainClock.advanceTimeBy(1_000)
        screen.onNodeWithText("DECLASSIFYING…").assertDoesNotExist()
    }

    @Test
    fun `the cross closes it`() {
        show()
        screen.onNodeWithContentDescription("Close").performClick()
        screen.waitForIdle()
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
        screen.onNodeWithText("FRAGMENT").assertIsSelected()
        screen.onNodeWithText("SOURCE").assertIsNotSelected().performClick()
        screen.onNodeWithText("SOURCE").assertIsSelected()
    }

    @Test
    fun `the arrows go through the file's withheld parts`() {
        show(hints = listOf("One", "Two", "Three"), hint = "Two")
        screen.onNodeWithText("2/3").assertIsDisplayed()
        screen.onNodeWithContentDescription("Next withheld part").performClick()
        screen.onNodeWithText("3/3").assertIsDisplayed()
        screen.onNodeWithContentDescription("Next withheld part").assertIsNotEnabled()
        screen.onNodeWithContentDescription("Previous withheld part").performClick()
        screen.onNodeWithContentDescription("Previous withheld part").performClick()
        screen.onNodeWithText("1/3").assertIsDisplayed()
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
        // The page's own script asks for them over https instead (PAGE_TOUCHES).
        assertEquals(WebSettings.MIXED_CONTENT_NEVER_ALLOW, web()!!.settings.mixedContentMode)
    }

    @Test
    fun `a page opened by http opens over https`() {
        show("http://example.org/notes")
        assertEquals("https://example.org/notes", shadowOf(web()).lastLoadedUrl)
    }

    @Test
    fun `a frame inside the page never moves the page or opens the reader`() {
        show()
        val view = web()!!
        val guard = shadowOf(view).webViewClient
        assertEquals(false, guard.shouldOverrideUrlLoading(view, request("https://scpwiki.com/scp-173")))
        assertEquals(emptyList<String>(), opened)
        assertEquals(true, guard.shouldOverrideUrlLoading(view, request("http://example.org/frame")))
        assertEquals("https://scpwiki.com/scp-0000", shadowOf(view).lastLoadedUrl)
    }

    @Test
    fun `a page that couldn't be reached opens on the part alone again, once tried again`() {
        show()
        val view = web()!!
        val guard = shadowOf(view).webViewClient
        screen.runOnUiThread {
            guard.onReceivedError(view, request("https://scpwiki.com/scp-0000", page = true), TestWebResourceError(ERROR_HOST_LOOKUP, "offline"))
            // The web view shows its own error page, and says that page has finished.
            guard.onPageFinished(view, "https://scpwiki.com/scp-0000")
        }
        screen.waitForIdle()
        screen.runOnUiThread { shadowOf(view).lastEvaluatedJavascriptCallback?.onReceiveValue("false") }
        screen.onNodeWithText("Retry").performClick()
        screen.waitForIdle()
        // NO CONNECTION stays a moment, in case the answer comes at once.
        screen.mainClock.advanceTimeBy(400)
        screen.onNodeWithText("FRAGMENT").assertIsSelected()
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
    fun `tried again, NO CONNECTION stays until there is an answer, and then the page is covered while it comes`() {
        show()
        val view = web()!!
        // Long enough for the first wait to be over.
        screen.mainClock.advanceTimeBy(11_000)
        screen.runOnUiThread {
            shadowOf(view).webViewClient
                .onReceivedError(view, request("https://scpwiki.com/scp-0000", page = true), TestWebResourceError(ERROR_HOST_LOOKUP, "offline"))
            shadowOf(view).webChromeClient.onProgressChanged(view, 100)
        }
        screen.waitForIdle()
        screen.mainClock.autoAdvance = false
        screen.onNodeWithText("Retry").performClick()
        screen.mainClock.advanceTimeBy(100)
        screen.onNodeWithText("NO CONNECTION").assertExists()
        screen.mainClock.advanceTimeBy(600)
        screen.onNodeWithText("NO CONNECTION").assertDoesNotExist()
        screen.onNodeWithText("DECLASSIFYING…").assertExists()
    }

    @Test
    fun `a crashed page says so, the app goes on, and trying again opens a new page`() {
        show()
        val view = web()!!
        touch(view)
        val gone = object : RenderProcessGoneDetail() {
            override fun didCrash() = true
            override fun rendererPriorityAtExit() = 0
        }
        screen.runOnUiThread { assertTrue(shadowOf(view).webViewClient.onRenderProcessGone(view, gone)) }
        assertFalse("a dead page keeps no focus: taken away with it, it would crash the app", view.hasFocus())
        screen.onNodeWithText("NO CONNECTION").assertExists()
        screen.onNodeWithText("The file itself is saved here.").assertExists()
        screen.onNodeWithText("Retry").assertExists().performClick()
        screen.waitForIdle()
        assertTrue("a new web view", web() !== view)
        assertEquals("https://scpwiki.com/scp-0000", shadowOf(web()).lastLoadedUrl)
    }

    @Test
    fun `a page is touched up as soon as it shows`() {
        show()
        val view = web()!!
        screen.runOnUiThread { shadowOf(view).webViewClient.onPageCommitVisible(view, "https://scpwiki.com/scp-0000") }
        assertEquals(PAGE_TOUCHES, shadowOf(view).lastEvaluatedJavascript)
    }

    @Test
    fun `a footnote number in the page opens the app's footnote card`() {
        show()
        val view = web()!!
        screen.runOnUiThread {
            assertTrue(
                shadowOf(
                    view,
                ).webViewClient.shouldOverrideUrlLoading(view, request("redacted://footnote/3?t=Moved%20at%20night.", page = true)),
            )
        }
        screen.onNodeWithText("FOOTNOTE 3").assertExists()
        screen.onNodeWithText("Moved at night.").assertExists()
    }

    @Test
    fun `a page is touched up again once it has come in, for what came after it showed`() {
        show()
        val view = web()!!
        screen.runOnUiThread { shadowOf(view).webViewClient.onPageFinished(view, "https://scpwiki.com/scp-0000") }
        assertEquals(PAGE_TOUCHES, shadowOf(view).lastEvaluatedJavascript)
    }

    @Test
    fun `the switch and the arrows sit in one pill at the bottom, each arrow finger-wide`() {
        show(hints = listOf("One", "Two", "Three"))
        val page = screen.onRoot().getUnclippedBoundsInRoot()
        val pill = screen.onNodeWithTag("parts").getUnclippedBoundsInRoot()
        assertTrue("$pill in $page", pill.top > page.bottom * 0.75f)
        val next = screen.onNodeWithContentDescription("Next withheld part").getUnclippedBoundsInRoot()
        assertTrue("$next", next.right - next.left >= 48.dp && next.bottom - next.top >= 48.dp)
    }

    @Test
    fun `while the page scrolls the pill steps aside, and it comes back when the page rests`() {
        show()
        screen.mainClock.autoAdvance = false
        val view = web()!!
        // The test's web view is a stand-in that doesn't scroll: the page's scroll listener is called as a real scroll would.
        screen.runOnUiThread { scrollListener(view).onScrollChange(view, 0, 400, 0, 0) }
        Snapshot.sendApplyNotifications()
        // Once its way out has ended, and well before the page counts as resting.
        screen.mainClock.advanceTimeBy(500)
        screen.onNodeWithTag("parts").assertDoesNotExist()
        screen.mainClock.advanceTimeBy(1_500)
        screen.onNodeWithTag("parts").assertExists()
    }

    private fun scrollListener(view: View): View.OnScrollChangeListener {
        val info = View::class.java.getDeclaredMethod("getListenerInfo").apply { isAccessible = true }.invoke(view)!!
        return info.javaClass.getDeclaredField("mOnScrollChangeListener").apply {
            isAccessible = true
        }.get(info) as View.OnScrollChangeListener
    }

    @Test
    fun `it tells which pages came up, not those that are missing or can't be reached`() {
        val page = "https://scp-int.wikidot.com/scp-aa-000"
        show(page, emptyList())
        val guard = shadowOf(web()).webViewClient
        val view = web()!!
        guard.shouldInterceptRequest(view, request(page, page = true))
        guard.onPageFinished(view, page)
        assertEquals(listOf(page), shown)
        guard.shouldInterceptRequest(view, request("$page-b", page = true))
        guard.onReceivedHttpError(view, request("$page-b", page = true), WebResourceResponse("text/html", "utf-8", null))
        guard.onPageFinished(view, "$page-b")
        assertEquals(listOf(page), shown)
    }
}
