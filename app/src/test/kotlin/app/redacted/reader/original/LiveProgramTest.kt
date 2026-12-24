package app.redacted.reader.original

import android.webkit.CookieManager
import app.redacted.reader.ScreenTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf

class LiveProgramTest : ScreenTest() {
    @Test
    fun `a program made narrow fills whatever it is shown in, also when it gets smaller again`() {
        screen.runOnUiThread {
            val program = LiveProgram(screen.activity, "/scp-0000/html/1", {}, {})
            val asked = { shadowOf(program.view).lastEvaluatedJavascript }
            // Two pixels to a dp here: 600 px are 300 of the page's own.
            program.shownAt(600)
            assertNull("nothing is known of it yet", asked())
            program.fill(400)
            assertEquals(widthOf(400, 0.75f), asked())
            program.shownAt(1600)
            assertEquals("the whole screen", widthOf(400, 2f), asked())
            program.shownAt(600)
            assertEquals("back on the page", widthOf(400, 0.75f), asked())
            program.close()
        }
    }

    @Test
    fun `a program that goes leaves no cookies behind`() {
        screen.runOnUiThread {
            val program = LiveProgram(screen.activity, "/scp-0000/html/1", {}, {})
            CookieManager.getInstance().setCookie("https://scp-wiki.wikidot.com", "seen=lamp")
            assertTrue(CookieManager.getInstance().hasCookies())
            program.close()
            assertFalse(CookieManager.getInstance().hasCookies())
        }
    }

    @Test
    fun `a page has no way to a server that the guard is never asked about`() {
        listOf("WebSocket", "WebTransport", "RTCPeerConnection", "Worker", "SharedWorker").forEach { assertTrue(it, "'$it'" in NO_BACK_DOORS) }
    }
}
