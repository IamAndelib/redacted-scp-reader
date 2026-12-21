package app.redacted.reader.reader

import android.graphics.Bitmap
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.original.OriginalScreen
import app.redacted.reader.model.ReaderSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every wait looks the same: black bars lifting off lines, DECLASSIFYING…, and only once the wait is noticeable. */
class DeclassifyingTest : ScreenTest() {
    private fun waitFor(ms: Long) = screen.mainClock.advanceTimeBy(ms)

    private fun shows(yes: Boolean) {
        val found = screen.onNodeWithText("DECLASSIFYING…").let { runCatching { it.assertExists() }.isSuccess }
        if (yes) assertTrue("DECLASSIFYING… should show", found) else assertFalse("DECLASSIFYING… should not show yet", found)
    }

    @Test
    fun `a short wait shows nothing, and after 300 ms the lifting bars come`() {
        screen.mainClock.autoAdvance = false
        screen.setContent { RedactedTheme { Declassifying() } }
        waitFor(250)
        shows(false)
        waitFor(100)
        shows(true)
        screen.onNodeWithContentDescription("Loading").assertExists()
    }

    private fun picture(): Bitmap = screen.onNodeWithTag("loader").captureToImage().asAndroidBitmap()

    private fun moves(still: Boolean): Boolean {
        screen.mainClock.autoAdvance = false
        screen.setContent { RedactedTheme { Declassifying(Modifier.size(300.dp, 200.dp).testTag("loader"), still = still) } }
        waitFor(1000)
        val before = picture()
        waitFor(600)
        return !before.sameAs(picture())
    }

    @Test
    fun `the bars lift in turn`() = assertTrue(moves(still = false))

    @Test
    fun `with the phone's animations off it stands still`() = assertFalse(moves(still = true))

    @Test
    fun `a file being fetched shows it`() {
        screen.mainClock.autoAdvance = false
        screen.setContent { RedactedTheme { ReadingPage("SCP-0000", ReaderState.Loading, ReaderSettings(), {}, {}, {}, {}, {}, {}) } }
        waitFor(400)
        shows(true)
    }

    @Test
    fun `a picture on its way shows it inside its frame`() {
        val pictures = MadeUpPictures(screen.activity)
        screen.mainClock.autoAdvance = false
        screen.setContent { RedactedTheme { WithPictures(pictures) { BlockView(picture("slow.jpg"), actions()) } } }
        waitFor(400)
        shows(true)
    }

    @Test
    fun `the original shows it until its page has come`() {
        screen.mainClock.autoAdvance = false
        screen.setContent { RedactedTheme { OriginalScreen("https://scpwiki.com/scp-0000", "Original · SCP-0000", hint = null, hints = emptyList(), onFile = {}, onClose = {}) } }
        waitFor(400)
        shows(true)
    }
}
