package app.redacted.reader.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import org.junit.Assert.assertEquals
import org.junit.Test

class CrossReferenceTest : ScreenTest() {
    private var state by mutableStateOf<ReaderState>(ReaderState.Loading)
    private val taps = mutableListOf<String>()

    private fun open(slug: String = "scp-131", from: String = "scp-173") = screen.setContent {
        RedactedTheme { CrossReference(Reference(slug, state), from, { taps += "access" }, { taps += "again" }, { taps += "close" }) }
    }

    @Test
    fun `the file next to this one is called so, not a cross-reference`() {
        var target by mutableStateOf("scp-131")
        screen.setContent { RedactedTheme { CrossReference(Reference(target, state), "scp-173", {}, {}, {}) } }
        screen.onNodeWithText("CROSS-REFERENCE").assertIsDisplayed()
        for ((slug, label) in listOf("scp-174" to "NEXT FILE", "scp-172" to "PREVIOUS FILE")) {
            screen.runOnUiThread { target = slug }
            screen.onNodeWithText(label).assertIsDisplayed()
            screen.onNodeWithText("CROSS-REFERENCE").assertDoesNotExist()
        }
    }

    @Test
    fun `the number is there at once, class and length follow`() {
        open()
        listOf("CROSS-REFERENCE", "SCP-131", "Retrieving…", "Access file").forEach { screen.onNodeWithText(it).assertIsDisplayed() }
        state = ReaderState.Shown(Lamp)
        screen.onNodeWithText("Euclid · 1 min").assertIsDisplayed()
        screen.onNodeWithText("Access file").performClick()
        assertEquals(listOf("access"), taps)
    }

    @Test
    fun `a cross closes it`() {
        open()
        screen.onNodeWithContentDescription("Close").assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        screen.waitForIdle()
        assertEquals(listOf("close"), taps)
    }

    @Test
    fun `a problem is named, with a way to try again`() {
        state = ReaderState.Problem(ProblemKind.OFFLINE)
        open()
        screen.onNodeWithText("No internet connection", substring = true).assertIsDisplayed()
        screen.onNodeWithText("Access file").assertDoesNotExist()
        screen.onNodeWithText("Try again").performClick()
        state = ReaderState.Problem(ProblemKind.NOT_FOUND)
        screen.onNodeWithText("Try again").assertDoesNotExist()
        assertEquals(listOf("again"), taps)
    }

    @Test
    fun `a page without a number goes by its name`() {
        open("taboo")
        screen.onNodeWithText("Taboo").assertIsDisplayed()
    }
}
