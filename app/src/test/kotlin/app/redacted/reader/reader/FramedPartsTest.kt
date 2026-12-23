package app.redacted.reader.reader

import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.LinkTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.util.DataSource

/** What the author set into the page: videos, small pages to read, and programs. All of it in its place. */
class FramedPartsTest : ScreenTest() {
    private val opened = mutableListOf<String?>()
    private val followed = mutableListOf<LinkTarget>()

    private fun page(vararg blocks: Block) = screen.setContent {
        RedactedTheme {
            Column { BlockColumn(blocks.toList(), BlockActions(onLink = { followed += it }, onOpenOriginal = { opened += it })) }
        }
    }

    private fun web(view: View = screen.activity.window.decorView): WebView? = view as? WebView
        ?: (view as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { web(group.getChildAt(it)) } }

    private fun known(length: Int = 24_000) = ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(FOOTAGE), ShadowMediaPlayer.MediaInfo(length, 0))

    @Test
    fun `a video on the wiki's servers plays in the page`() {
        known()
        page(text("The tape was copied."), Block.Footage(FOOTAGE))
        screen.onNodeWithContentDescription("Pause").assertDoesNotExist()
        screen.onNodeWithTag("footage").performClick()
        screen.mainClock.advanceTimeBy(1_000)
        screen.onNodeWithContentDescription("Pause").assertIsDisplayed()
        screen.onNodeWithText("/ 00:24", substring = true).assertIsDisplayed()
        screen.onNodeWithText("The tape was copied.").assertIsDisplayed()
    }

    @Test
    fun `the mark in its corner fills the screen, and closing that goes on in the page`() {
        known()
        page(Block.Footage(FOOTAGE))
        screen.onNodeWithTag("footage").performClick()
        screen.mainClock.advanceTimeBy(1_000)
        screen.onNodeWithContentDescription("Fill the screen").performClick()
        screen.onNodeWithText("RECOVERED FOOTAGE").assertIsDisplayed()
        screen.onNodeWithContentDescription("Close").performClick()
        screen.onNodeWithText("RECOVERED FOOTAGE").assertDoesNotExist()
        screen.onNodeWithContentDescription("Pause").assertIsDisplayed()
    }

    @Test
    fun `a video pauses when the app leaves the screen`() {
        known()
        page(Block.Footage(FOOTAGE))
        screen.onNodeWithTag("footage").performClick()
        screen.mainClock.advanceTimeBy(1_000)
        screen.onNodeWithContentDescription("Pause").assertIsDisplayed()
        screen.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        screen.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        screen.mainClock.advanceTimeBy(600)
        screen.onNodeWithContentDescription("Pause").assertDoesNotExist()
    }

    @Test
    fun `a video that can't play says so, with another try and the original`() {
        ShadowMediaPlayer.addException(DataSource.toDataSource(FOOTAGE), java.io.IOException("gone"))
        page(Block.Footage(FOOTAGE))
        screen.onNodeWithTag("footage").performClick()
        screen.mainClock.advanceTimeBy(1_000)
        screen.onNodeWithText("RECORDING NOT RECOVERED").assertIsDisplayed()
        screen.onNodeWithText("Retry").assertIsDisplayed()
        screen.onNodeWithText("Access original").performClick()
        screen.waitForIdle()
        assertEquals(1, opened.size)
    }

    @Test
    fun `the author's own page is read like the rest`() {
        page(Block.Framed(listOf(text("The lamp hums."), text("It stops at dawn."))), text("After it."))
        screen.onNodeWithText("The lamp hums.").assertIsDisplayed()
        screen.onNodeWithText("It stops at dawn.").assertIsDisplayed()
    }

    @Test
    fun `one that shows nothing takes no room`() {
        page(text("Before."), Block.Framed(emptyList()), text("After."))
        val gap = screen.onNodeWithText("After.").getUnclippedBoundsInRoot().top - screen.onNodeWithText("Before.").getUnclippedBoundsInRoot().bottom
        assertEquals(16f, gap.value, 1f)
    }

    @Test
    fun `a program sleeps until it is activated, then runs in its place`() {
        page(Block.Live(FRAME))
        screen.onNodeWithText("LIVE EXHIBIT").assertIsDisplayed()
        screen.onNodeWithText("Dormant. Contained.").assertIsDisplayed()
        assertNull(web())
        screen.onNodeWithText("STANDBY").performClick()
        screen.waitForIdle()
        assertEquals("https://scpwiki.com$FRAME", shadowOf(web()).lastLoadedUrl)
        screen.onNodeWithText("STANDBY").assertDoesNotExist()
        screen.onNodeWithText("LIVE").assertIsDisplayed()
    }

    @Test
    fun `a running program has the wiki's servers and nothing else, and leads nowhere by itself`() {
        page(Block.Live(FRAME))
        screen.onNodeWithText("STANDBY").performClick()
        screen.waitForIdle()
        val view = web()!!
        val guard = shadowOf(view).webViewClient
        assertFalse(view.settings.allowFileAccess)
        assertNull(guard.shouldInterceptRequest(view, asks("https://scp-wiki.wdfiles.com/local--files/scp-0000/hum.js", page = false)))
        assertEquals(403, guard.shouldInterceptRequest(view, asks("https://ads.example.org/x.js", page = false))!!.statusCode)
        // The wiki sends a frame on to the server of its files.
        assertFalse(guard.shouldOverrideUrlLoading(view, asks("https://scp-wiki.wdfiles.com/local--html/scp-0000/1/", redirect = true)))
        assertTrue(guard.shouldOverrideUrlLoading(view, asks("https://ads.example.org/", redirect = true)))
        assertTrue(guard.shouldOverrideUrlLoading(view, asks("https://ads.example.org/")))
        assertTrue(followed.isEmpty())
        assertTrue(guard.shouldOverrideUrlLoading(view, asks("https://scpwiki.com/scp-0001", touched = true)))
        assertEquals(listOf<LinkTarget>(LinkTarget.File("scp-0001")), followed)
    }

    @Test
    fun `a program that can't be reached says so, with another try and the original`() {
        page(Block.Live(FRAME))
        screen.onNodeWithText("STANDBY").performClick()
        screen.waitForIdle()
        val view = web()!!
        screen.runOnUiThread { shadowOf(view).webViewClient.onReceivedError(view, asks("https://scpwiki.com$FRAME"), null) }
        screen.onNodeWithText("EXHIBIT NOT RECOVERED").assertIsDisplayed()
        screen.onNodeWithText("Access original").performClick()
        screen.waitForIdle()
        assertEquals(listOf<String?>(FRAME), opened)
        screen.onNodeWithText("Retry").performClick()
        screen.waitForIdle()
        assertNotNull(web())
    }

    @Test
    fun `deactivated, it sleeps again and its page is gone`() {
        page(Block.Live(FRAME))
        screen.onNodeWithText("STANDBY").performClick()
        screen.waitForIdle()
        val view = web()!!
        screen.onNodeWithText("Deactivate").performClick()
        screen.onNodeWithText("STANDBY").assertIsDisplayed()
        assertNull(web())
        assertTrue(shadowOf(view).wasDestroyCalled())
    }

    @Test
    fun `over the whole screen the same program goes on, and comes back to its place`() {
        page(Block.Live(FRAME))
        screen.onNodeWithText("STANDBY").performClick()
        screen.waitForIdle()
        val view = web()!!
        screen.onNodeWithContentDescription("Fill the screen").performClick()
        screen.onNodeWithTag("live-screen").assertIsDisplayed()
        assertNull("it isn't on the page meanwhile", web())
        assertFalse(shadowOf(view).wasDestroyCalled())
        screen.onNodeWithContentDescription("Turn sideways").assertIsDisplayed()
        screen.onNodeWithContentDescription("Close").performClick()
        screen.waitForIdle()
        assertSame(view, web())
    }

    /**
     * On a phone the page is laid out in the very moment the program is taken off it, when that had the focus. What was
     * half gone then must not be laid out again.
     */
    @Test
    fun `the page can be laid out while its program leaves for the whole screen`() {
        val rows = LazyListState()
        screen.setContent {
            RedactedTheme {
                LazyColumn(state = rows) {
                    item { BlockColumn(listOf(text("Before."), Block.Live(FRAME)), BlockActions(onLink = { }, onOpenOriginal = { })) }
                    items(40) { Text("Line $it") }
                }
            }
        }
        screen.onNodeWithText("STANDBY").performClick()
        screen.waitForIdle()
        val view = web()!!
        val page = generateSequence(view.parent) { it.parent }.filterIsInstance<ViewRootForTest>().first()
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) = page.measureAndLayoutForTest()
        })
        repeat(2) {
            screen.onNodeWithContentDescription("Fill the screen").performClick()
            screen.onNodeWithTag("live-screen").assertIsDisplayed()
            screen.runOnUiThread { rows.dispatchRawDelta(40f) }
            // Laid out anew, as after a turn of the phone.
            screen.runOnUiThread { (page as View).run { layout(0, 0, width, height - 100) } }
            screen.waitForIdle()
            screen.onNodeWithContentDescription("Close").performClick()
            screen.waitForIdle()
            assertSame(view, web())
        }
        screen.onNodeWithText("Deactivate").performClick()
        screen.runOnUiThread { (page as View).run { layout(0, 0, width, height - 100) } }
        screen.onNodeWithText("STANDBY").assertIsDisplayed()
    }

    /** What crashed on a phone: the page still held the focus for a program that was already leaving. */
    @Test
    fun `touched before, a program gives the focus back before it leaves its place`() {
        var focus = false
        val atLeaving = mutableListOf<Boolean>()
        screen.setContent {
            RedactedTheme {
                Column(Modifier.onFocusChanged { focus = it.hasFocus }) {
                    BlockColumn(listOf(Block.Live(FRAME)), BlockActions(onLink = { }, onOpenOriginal = { }))
                }
            }
        }
        screen.onNodeWithText("STANDBY").performClick()
        screen.waitForIdle()
        val view = web()!!
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) {
                atLeaving += focus
            }
        })
        touch(view)
        assertTrue("the page knows of the focus", focus)
        screen.onNodeWithContentDescription("Fill the screen").performClick()
        screen.onNodeWithTag("live-screen").assertIsDisplayed()
        screen.onNodeWithContentDescription("Close").performClick()
        screen.waitForIdle()
        touch(view)
        assertTrue("it can be touched again", focus)
        screen.onNodeWithText("Deactivate").performClick()
        screen.onNodeWithText("STANDBY").assertIsDisplayed()
        assertEquals("on its way to the whole screen, back, and to sleep", listOf(false, false, false), atLeaving)
    }

    private fun asks(url: String, page: Boolean = true, redirect: Boolean = false, touched: Boolean = false) = object : WebResourceRequest {
        override fun getUrl(): Uri = Uri.parse(url)
        override fun isForMainFrame() = page
        override fun isRedirect() = redirect
        override fun hasGesture() = touched
        override fun getMethod() = "GET"
        override fun getRequestHeaders() = emptyMap<String, String>()
    }

    private companion object {
        const val FOOTAGE = "https://scp-wiki.wdfiles.com/local--files/scp-0000/shed.mp4"
        const val FRAME = "/scp-0000/html/63d4a27-42509"
    }
}
