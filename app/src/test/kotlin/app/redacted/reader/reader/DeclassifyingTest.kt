package app.redacted.reader.reader

import android.graphics.Bitmap
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.original.OriginalScreen
import org.junit.Assert.assertEquals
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

    @Test
    fun `DECLASSIFYING stays on one line, even with the phone's text large`() {
        screen.mainClock.autoAdvance = false
        screen.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                RedactedTheme { Declassifying(Modifier.size(360.dp, 640.dp)) }
            }
        }
        waitFor(400)
        val layout = mutableListOf<TextLayoutResult>()
        screen.onNodeWithText("DECLASSIFYING…").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layout) }
        assertEquals(1, layout.single().lineCount)
        // Whole: drawn as wide as the word, no dots cut off at the edge.
        val drawn = layout.single()
        assertTrue(drawn.size.width >= drawn.multiParagraph.intrinsics.maxIntrinsicWidth.toInt())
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
        screen.setContent {
            RedactedTheme {
                OriginalScreen("https://scpwiki.com/scp-0000", "Original · SCP-0000", hint = null, hints = emptyList(), onFile = {
                }, onClose = {})
            }
        }
        waitFor(400)
        shows(true)
    }

    @Test
    fun `a picture opened full screen shows it while it comes, light on the black`() {
        val pictures = MadeUpPictures(screen.activity)
        screen.mainClock.autoAdvance = false
        screen.setContent {
            RedactedTheme(dark = false) {
                WithPictures(pictures) { PictureScreen(Exhibits("SCP-0000", listOf(picture("slow.jpg"))), 0, pictures.loader, {}) {} }
            }
        }
        waitFor(400)
        shows(true)
        val seen = screen.onNodeWithTag("exhibits").captureToImage().asAndroidBitmap()
        assertTrue("the bars should be light on black, brightest ${brightest(seen)}", brightest(seen) > 0.6f)
        pictures.arrive.complete(Unit)
        screen.mainClock.autoAdvance = true
        screen.waitUntil(5000) { screen.onAllNodesWithText("DECLASSIFYING…").fetchSemanticsNodes().isEmpty() }
    }
}

/** The lightness (0 to 1) of the lightest pixel: anything drawn on black in a dark ink stays near 0. */
internal fun brightest(picture: Bitmap): Float {
    var most = 0f
    for (y in 0 until picture.height) {
        for (x in 0 until picture.width) {
            val c = picture.getPixel(x, y)
            most = maxOf(most, (0.299f * ((c shr 16) and 0xFF) + 0.587f * ((c shr 8) and 0xFF) + 0.114f * (c and 0xFF)) / 255f)
        }
    }
    return most
}
