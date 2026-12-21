package app.redacted.reader.original

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuietPlayerTest {
    @Test
    fun `the style sheet reaches only the players' own frames`() {
        assertEquals(setOf("https://www.youtube-nocookie.com", "https://player.vimeo.com"), QUIET_ORIGINS)
    }

    @Test
    fun `everything in a player is hidden but the video, and an ad shows whole`() {
        val css = QUIET_CSS.replace(" ", "")
        assertTrue(css, css.contains("*{visibility:hidden!important}"))
        assertTrue(css, css.contains("video{visibility:visible!important}"))
        // An ad keeps its own buttons, Skip among them: the app's deck can't skip one.
        assertTrue(css, css.contains(".ad-showing,.ad-showing*{visibility:visible!important}"))
    }

    @Test
    fun `the style is in place before the player draws anything`() {
        // Run at the document's start, when only its root element exists.
        assertTrue(QUIET_PLAYER, QUIET_PLAYER.contains("document.documentElement.appendChild"))
        assertTrue(QUIET_PLAYER, QUIET_PLAYER.contains(QUIET_CSS))
    }
}
