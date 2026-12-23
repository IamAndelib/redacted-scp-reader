package app.redacted.reader.reader

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.archive.LocalStacks
import app.redacted.reader.archive.madeUpStacks
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.ArticleType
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
        screen.waitForIdle()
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
    fun `tried again, the card keeps its problem until there is an answer, but another file starts afresh`() {
        var reference by mutableStateOf(Reference("scp-131", ReaderState.Problem(ProblemKind.OFFLINE)))
        screen.setContent { RedactedTheme { CrossReference(reference, "scp-173", {}, {}, {}) } }
        screen.waitForIdle()
        screen.mainClock.autoAdvance = false
        fun shows(next: Reference) {
            screen.runOnUiThread {
                reference = next
                Snapshot.sendApplyNotifications()
            }
            screen.mainClock.advanceTimeBy(100)
        }
        shows(Reference("scp-131", ReaderState.Loading))
        screen.onNodeWithText("Retry").assertExists()
        shows(Reference("scp-132", ReaderState.Loading))
        screen.onNodeWithText("Retry").assertDoesNotExist()
        screen.onNodeWithText("Access file").assertExists()
    }

    @Test
    fun `a problem is named, with a way to try again`() {
        state = ReaderState.Problem(ProblemKind.OFFLINE)
        open()
        screen.onNodeWithText("NOT ON THIS DEVICE").assertIsDisplayed()
        screen.onNodeWithText("Access file").assertDoesNotExist()
        screen.onNodeWithText("Retry").performClick()
        screen.waitForIdle()
        state = ReaderState.Problem(ProblemKind.NOT_FOUND)
        screen.onNodeWithText("Retry").assertDoesNotExist()
        assertEquals(listOf("again"), taps)
    }

    @Test
    fun `a page without a number goes by its address until it comes, then by its title and kind`() {
        open("lamp-duty")
        screen.onNodeWithText("Lamp duty").assertIsDisplayed()
        state =
            ReaderState.Shown(Lamp.copy(slug = "lamp-duty", title = "The Lamp Proposal", type = ArticleType.TALE, classes = emptyList()))
        screen.onNodeWithText("The Lamp Proposal").assertIsDisplayed()
        screen.onNodeWithText("Lamp duty").assertDoesNotExist()
        screen.onNodeWithText("Tale · 1 min").assertIsDisplayed()
    }

    @Test
    fun `a numbered file keeps its number when its page comes`() {
        open()
        state = ReaderState.Shown(Lamp.copy(title = "SCP-131 - Some Other Name"))
        screen.onNodeWithText("SCP-131").assertIsDisplayed()
    }

    private fun openListed(slug: String) = screen.setContent {
        CompositionLocalProvider(LocalStacks provides madeUpStacks()) {
            RedactedTheme { CrossReference(Reference(slug, state), "scp-173", {}, {}, {}) }
        }
    }

    @Test
    fun `the title from the list is there while the file is fetched`() {
        openListed("scp-131")
        listOf("SCP-131", "Lamp", "Retrieving…").forEach { screen.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun `an unassigned number says so and can't be opened, unless its page is there after all`() {
        openListed("scp-003")
        screen.onNodeWithText("Unassigned").assertIsDisplayed()
        screen.onNodeWithText("Access file").assertDoesNotExist()
        state = ReaderState.Shown(Lamp.copy(slug = "scp-003"))
        screen.onNodeWithText("Access file").assertIsDisplayed()
    }

    @Test
    fun `a file whose title is on the list isn't called never assigned when its page is missing`() {
        state = ReaderState.Problem(ProblemKind.NOT_FOUND)
        openListed("scp-131")
        screen.onNodeWithText("NO FILE ON RECORD").assertIsDisplayed()
        screen.onNodeWithText("This number was never assigned.").assertDoesNotExist()
    }
}
