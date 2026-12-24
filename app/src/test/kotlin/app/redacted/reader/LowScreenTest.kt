package app.redacted.reader

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import app.redacted.reader.archive.ArchiveActions
import app.redacted.reader.archive.SeriesPage
import app.redacted.reader.archive.StackFile
import app.redacted.reader.archive.madeUpStacks
import app.redacted.reader.data.ArchiveView
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Section
import app.redacted.reader.query.QueryActions
import app.redacted.reader.query.QueryPage
import app.redacted.reader.query.QueryState
import app.redacted.reader.reader.LocalNightLayer
import app.redacted.reader.reader.NightLayer
import app.redacted.reader.reader.PlaceBar
import app.redacted.reader.reader.ReadingSheet
import app.redacted.reader.reader.SheetTab
import app.redacted.reader.reader.TopBar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/** A phone lying sideways: what the bars and the query give up goes to what is read. */
@Config(application = Application::class, sdk = [35], qualifiers = "w891dp-h411dp-land-xhdpi")
class LowScreenTest : ScreenTest() {
    private fun bounds(said: String) = screen.onNodeWithContentDescription(said).assertIsDisplayed().getBoundsInRoot()

    @Test
    fun `the query stands beside the title, the hundreds in one row, and files show`() {
        screen.setContent { RedactedTheme { SeriesPage(1, madeUpStacks(), ArchiveView.TABLE, ArchiveActions()) } }
        val title = screen.onNodeWithText("Series II").getBoundsInRoot()
        val query = screen.onNodeWithText("Query the archive").getBoundsInRoot()
        assertTrue("$title, $query", query.left > title.right && query.top < title.bottom)
        val hundreds = listOf("1000", "1900").map { screen.onNodeWithText(it).getBoundsInRoot().top }
        assertEquals(hundreds[0], hundreds[1])
        // Two rows, many numbers in each, the last place for all.
        val first = bounds("SCP-1000, The Humming Shed, Safe")
        val all = bounds("Show all, 1000–1099")
        assertTrue("$first, $all", all.top > first.top && all.top < first.bottom + 10.dp)
        assertTrue("$first is narrow, but not too narrow to hit", first.right - first.left in 43.dp..56.dp)
    }

    @Test
    fun `lines stand in two columns`() {
        screen.setContent { RedactedTheme { SeriesPage(1, madeUpStacks(), ArchiveView.LIST, ArchiveActions()) } }
        assertEquals(bounds("SCP-1000, The Humming Shed, Safe").top, bounds("SCP-1001, Lamp, Explained").top)
    }

    @Test
    fun `the reader's bars are slim, and still a finger high`() {
        screen.setContent {
            RedactedTheme {
                Column {
                    TopBar("SCP-0000", null, {}, {})
                    PlaceBar("Description", 3) {}
                }
            }
        }
        screen.onNodeWithContentDescription("Back").assertTouchHeightIsEqualTo(48.dp)
        val bar = screen.onNodeWithTag("place-bar").getBoundsInRoot()
        assertEquals("the upper bar's end", 48.dp, bar.top)
        assertTrue("$bar", bar.bottom - bar.top in 48.dp..50.dp)
    }

    @Test
    fun `beside the panel the page is darkened once, by its own layer`() {
        screen.setContent {
            RedactedTheme {
                CompositionLocalProvider(LocalNightLayer provides NightLayer(dark = 0.5f, warm = 0.5f)) {
                    ReadingSheet(SheetTab.LIGHT, {}, emptyList(), null, {}, ReaderSettings()) {}
                }
            }
        }
        val beside = screen.onNodeWithTag("beside-panel").captureToImage().toPixelMap()[20, 200]
        assertEquals("$beside", 0f, beside.alpha, 0f)
    }

    @Test
    fun `the outline opens at the side, as high as the screen, and a tap beside it closes it`() {
        var closed = false
        screen.setContent {
            RedactedTheme { ReadingSheet(SheetTab.OUTLINE, { closed = it == null }, listOf(Section("Description", listOf(0))), null, {}, ReaderSettings()) {} }
        }
        val panel = screen.onNodeWithTag("side-panel").getBoundsInRoot()
        assertEquals(411.dp, panel.bottom - panel.top)
        assertEquals(891.dp, panel.right)
        screen.onNodeWithText("Description").assertIsDisplayed()
        screen.onNodeWithTag("side-panel").performClick()
        screen.waitForIdle()
        assertTrue("a tap inside closed it", !closed)
        screen.onNodeWithTag("beside-panel").performTouchInput { click(Offset(20f, 200f)) }
        assertTrue(closed)
    }

    @Test
    fun `the query's field is at the top, its files in two columns`() {
        val files = listOf(17, 18).map { StackFile("scp-0$it", it, "Lamp $it", null) }
        screen.setContent { RedactedTheme { QueryPage(QueryState(files = files, asked = "lamp"), TextFieldState("lamp"), QueryActions()) } }
        assertTrue(screen.onNode(hasSetTextAction()).getBoundsInRoot().bottom <= bounds("SCP-017, Lamp 17").top)
        assertEquals(bounds("SCP-017, Lamp 17").top, bounds("SCP-018, Lamp 18").top)
    }
}
