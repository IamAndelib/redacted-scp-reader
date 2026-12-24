package app.redacted.reader.reader

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.ReaderAlignment
import app.redacted.reader.model.ReaderFont
import app.redacted.reader.model.ReaderSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.shadows.ShadowDialog

/** The panel for the light, the text and the spacing, used as a reader does. */
class ReadingSettingsTest : ScreenTest() {
    private var settings by mutableStateOf(ReaderSettings())
    private var saves = 0
    private val article = Article(
        "scp-0000",
        "SCP-0000",
        "https://scpwiki.com/scp-0000",
        blocks = List(30) { text("Shelf $it hums. " + "The lamp of shelf $it burned. ".repeat(12)) },
    )

    private fun open(tab: String) {
        screen.setContent {
            RedactedTheme {
                ReadingPage("SCP-0000", ReaderState.Shown(article), settings, { change ->
                    settings = change(settings)
                    saves++
                }, {}, {}, {}, {}, {})
            }
        }
        screen.onNodeWithContentDescription("Reading settings").performClick()
        screen.onNodeWithText(tab).performClick()
    }

    /** Presses on the line, not at its edge: the slider's bounds reach past what takes a touch. */
    private fun SemanticsNodeInteraction.hold() = performTouchInput {
        down(percentOffset(0.2f, 0.5f))
        moveTo(center)
    }

    @Test
    fun `at night the panel still answers`() {
        settings = ReaderSettings(brightness = 20, warmth = 80)
        open("Spacing")
        screen.onNodeWithContentDescription("Margins: less").performClick()
        assertEquals(16, settings.margins)
    }

    @Test
    fun `no pale strip of the phone lies behind its buttons on a darkened page`() {
        val icons = BarIcons()
        screen.setContent {
            CompositionLocalProvider(LocalBarIcons provides icons) {
                RedactedTheme { ReadingPage("SCP-0000", ReaderState.Shown(article), settings, {}, {}, {}, {}, {}, {}) }
                icons.Apply()
            }
        }
        assertTrue("by day it is the phone's own matter", screen.activity.window.isNavigationBarContrastEnforced)
        settings = ReaderSettings(brightness = 20)
        screen.waitForIdle()
        assertFalse("the page", screen.activity.window.isNavigationBarContrastEnforced)
        screen.onNodeWithContentDescription("Reading settings").performClick()
        screen.waitForIdle()
        assertFalse("the panel", ShadowDialog.getLatestDialog().window!!.isNavigationBarContrastEnforced)
    }

    @Test
    fun `fonts and sides are chosen by a tap`() {
        open("Text")
        screen.onNodeWithText("OpenDyslexic").performScrollTo().performClick()
        screen.onNodeWithContentDescription("Justified").performClick()
        assertEquals(ReaderSettings(font = ReaderFont.OPEN_DYSLEXIC, alignment = ReaderAlignment.JUSTIFIED), settings)
    }

    @Test
    fun `a slider shows every value and saves the last one`() {
        open("Text")
        val slider = screen.onNodeWithContentDescription("Text size")
        slider.hold()
        screen.waitForIdle()
        assertEquals("nothing is saved on the way", 0, saves)
        slider.performTouchInput { moveTo(centerRight) }
        screen.waitForIdle()
        slider.performTouchInput { up() }
        screen.waitForIdle()
        assertEquals(32 to 1, settings.textSize to saves)
    }

    @Test
    fun `changes made before the first is saved are all kept`() {
        val waiting = mutableListOf<(ReaderSettings) -> ReaderSettings>()
        screen.setContent {
            RedactedTheme { ReadingPage("SCP-0000", ReaderState.Shown(article), settings, { waiting += it }, {}, {}, {}, {}, {}) }
        }
        screen.onNodeWithContentDescription("Reading settings").performClick()
        screen.onNodeWithText("Text").performClick()
        screen.onNodeWithContentDescription("Text size").performSemanticsAction(SemanticsActions.SetProgress) { it(24f) }
        screen.onNodeWithContentDescription("Justified").performClick()
        screen.onNodeWithText("Inter").performClick()
        screen.waitForIdle()
        val kept = waiting.fold(ReaderSettings()) { now, change -> change(now) }
        assertEquals(ReaderSettings(textSize = 24, alignment = ReaderAlignment.JUSTIFIED, font = ReaderFont.INTER), kept)
    }

    @Test
    fun `a value saved while the next slider is held doesn't undo it`() {
        val waiting = mutableListOf<(ReaderSettings) -> ReaderSettings>()
        screen.setContent {
            RedactedTheme { ReadingPage("SCP-0000", ReaderState.Shown(article), settings, { waiting += it }, {}, {}, {}, {}, {}) }
        }
        screen.onNodeWithContentDescription("Reading settings").performClick()
        val warmth = screen.onNodeWithContentDescription("Warmth")
        screen.onNodeWithContentDescription("Brightness").performSemanticsAction(SemanticsActions.SetProgress) { it(40f) }
        warmth.hold()
        screen.waitForIdle()
        settings = waiting[0](settings)
        screen.waitForIdle()
        warmth.performTouchInput { up() }
        screen.waitForIdle()
        waiting.drop(1).forEach { settings = it(settings) }
        assertEquals(40, settings.brightness)
        assertTrue("warmth ${settings.warmth}", settings.warmth > 30)
    }

    @Test
    fun `a slider that goes away while it is held lets go`() {
        var tab by mutableStateOf(SheetTab.TEXT)
        var tries = 0
        screen.setContent {
            RedactedTheme { ReadingSheet(tab, { tab = it ?: tab }, emptyList(), null, {}, settings, onTry = { tries++ }) { saves++ } }
        }
        screen.onNodeWithContentDescription("Text size").hold()
        screen.waitForIdle()
        assertTrue("the slider was held", tries > 0)
        tab = SheetTab.SPACING
        screen.waitForIdle()
        assertEquals(1, saves)
    }

    @Test
    fun `the held slider doesn't move`() {
        open("Light")
        val slider = screen.onNodeWithContentDescription("Warmth")
        val before = slider.getBoundsInRoot()
        slider.hold()
        screen.waitForIdle()
        slider.assert(SemanticsMatcher("is held at another value") { it.config[SemanticsProperties.StateDescription] != "0" })
        assertEquals(before, slider.getBoundsInRoot())
        slider.performTouchInput { up() }
    }

    @Test
    fun `minus and plus change one step, stop at the end and are easy to hit`() {
        settings = ReaderSettings(margins = 40)
        open("Spacing")
        val more = screen.onNodeWithContentDescription("Margins: more")
        more.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(48, settings.margins)
        more.assertIsNotEnabled()
        screen.onNodeWithContentDescription("Line spacing: less").performClick()
        assertEquals(15, settings.lineSpacing)
    }

    @Test
    fun `reset answers only when its own tab was changed`() {
        settings = ReaderSettings(warmth = 40)
        open("Spacing")
        screen.onNodeWithText("Reset").assertIsNotEnabled()
        screen.onNodeWithText("Light").performClick()
        screen.onNodeWithText("Reset").assertIsEnabled().performClick()
        screen.waitForIdle()
        assertEquals(ReaderSettings(), settings)
        screen.onNodeWithText("Reset").assertIsNotEnabled()
    }

    @Test
    fun `the paragraph at the top stays there, whatever changes`() {
        open("Text")
        screen.onNodeWithTag("article").performScrollToIndex(14)
        listOf(
            ReaderSettings(textSize = 30),
            ReaderSettings(font = ReaderFont.INTER, lineSpacing = 24),
            ReaderSettings(margins = 48, paragraphGap = 32, letterSpacing = 20),
        ).forEach {
            settings = it
            screen.waitForIdle()
            val top = screen.onNodeWithText("Shelf 14 hums.", substring = true).getBoundsInRoot()
            assertTrue("$it: $top", top.top < 200.dp && top.bottom > 0.dp)
        }
    }

    @Test
    fun `a screen reader can move a slider`() {
        open("Light")
        screen.onNodeWithContentDescription("Brightness").performSemanticsAction(SemanticsActions.SetProgress) { it(40f) }
        screen.waitForIdle()
        assertEquals(40, settings.brightness)
    }
}
