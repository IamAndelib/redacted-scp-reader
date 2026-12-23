package app.redacted.reader.reader

import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performFirstLinkClick
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.Span
import app.redacted.reader.model.linkTarget
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Test

/** Words that others take the place of at a touch. */
class SwapTextTest : ScreenTest() {
    private val restored by lazy { StateRestorationTester(screen) }
    private val opened = mutableListOf<LinkTarget>()

    private fun show(vararg spans: Span) = restored.setContent {
        RedactedTheme { Surface { BlockColumn(listOf(Block.Paragraph(spans.toList())), actions(onLink = { opened += it })) } }
    }

    private fun shown() = screen.onNode(hasText("Lamp", substring = true)).fetchSemanticsNode().config[SemanticsProperties.Text].joinToString("") { it.text }

    private fun tapLink() = screen.onNode(hasText("Lamp", substring = true)).performFirstLinkClick()

    private val name = Span.Swap(words("O5-0"), words("The Moth"))

    @Test
    fun `a tap puts the other words in place, each on its own, and the next one puts them back`() {
        show(Span.Text("Lamp for "), name, Span.Text(" and "), name)
        assertEquals("Lamp for O5-0 and O5-0", shown())
        tapLink()
        assertEquals("Lamp for The Moth and O5-0", shown())
        restored.emulateSavedInstanceStateRestore()
        assertEquals("Lamp for The Moth and O5-0", shown())
        tapLink()
        assertEquals("Lamp for O5-0 and O5-0", shown())
    }

    @Test
    fun `a link among them stays to be followed, beside the words that swap back`() {
        val link = Span.Link("/scp-0001", words("a note"))
        show(Span.Text("Lamp "), Span.Swap(listOf(link), words("was lit")))
        tapLink()
        assertEquals("Lamp a note was lit", shown())
        assertEquals(emptyList<LinkTarget>(), opened)
        tapLink()
        assertEquals(listOf(linkTarget("/scp-0001")), opened)
    }

    @Test
    fun `under bars of ink, the words still swap for a screen reader too`() {
        show(Span.Text("Lamp ██ "), name)
        assertEquals("Lamp redacted O5-0", shown())
        tapLink()
        assertEquals("Lamp redacted The Moth", shown())
        screen.onNodeWithText("Lamp redacted The Moth").assertExists()
    }

    @Test
    fun `looks swapped`() {
        val long = Span.Swap(words("Lamp or no lamp"), words("no lamp was ever there, whatever the moths in the hall have said"))
        show(long, Span.Text(", they say."))
        screen.onNode(hasText("Lamp", substring = true)).performFirstLinkClick()
        screen.mainClock.advanceTimeBy(1000)
        screen.onRoot().captureRoboImage("${System.getProperty("screenshots")}/swaps-swapped.png")
    }

    @Test
    fun `a swap inside another shows whole and doesn't take the place of the next`() {
        val link = Span.Link("/scp-0001", words("a note"))
        show(Span.Text("Lamp "), Span.Swap(words("wick"), listOf(link, Span.Text(" "), Span.Swap(words("oil"), words("smoke")))), Span.Text(" and "), name)
        tapLink()
        assertEquals("Lamp wick a note oil smoke and O5-0", shown())
    }
}
