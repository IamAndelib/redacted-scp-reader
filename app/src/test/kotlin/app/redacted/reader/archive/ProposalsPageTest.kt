package app.redacted.reader.archive

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Proposal
import app.redacted.reader.reader.ProblemKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Made-up files of 001: five in the first series, fewer in the others. */
internal val madeUpProposals = List(14) {
    val title = listOf("The First Lamp", "A Door With No Other Side", "Orchard", "What the Kettle Said to the Fog")[it % 4]
    Proposal("lamp-$it", "$title $it", "Dr. Lamp $it", series = (it / 5) * 4)
}

class ProposalsPageTest : ScreenTest() {
    private val done = mutableListOf<String>()
    private var state by mutableStateOf(ProposalsState(madeUpProposals, null))

    private fun show() {
        val actions = ArchiveActions(onOpen = { slug, _ -> done += slug }, onQuery = { done += "query" }, onBack = { done += "back" })
        screen.setContent { RedactedTheme { ProposalsPage(state, actions) { done += "retry" } } }
    }

    private fun scrollTo(text: String) = screen.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text))

    @Test
    fun `it says how many there are, by series`() {
        show()
        screen.onNodeWithText("SCP-001").assertExists()
        screen.onNodeWithText("14 files on record. One may be true.").assertExists()
        screen.onNodeWithText("Any one of the 14.").assertExists()
        listOf("Series I", "Series V", "Series IX").forEach(::scrollTo)
        screen.onAllNodesWithText("Series II").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
    }

    @Test
    fun `a line has the title and the code name, and opens its file`() {
        show()
        scrollTo("Orchard 2")
        screen.onNode(hasText("Orchard 2") and hasText("Dr. Lamp 2")).assertHasClickAction().assertHeightIsAtLeast(48.dp).performClick()
        screen.waitForIdle()
        assertEquals(listOf("lamp-2"), done)
    }

    @Test
    fun `random opens one of them, and another the next time`() {
        show()
        repeat(30) { screen.onNodeWithText("Random file").performClick() }
        assertEquals(30, done.size)
        assertTrue(madeUpProposals.map { it.slug }.containsAll(done))
        assertTrue("the same twice in a row", done.zipWithNext().none { (a, b) -> a == b })
    }

    @Test
    fun `without the list it says why, and asks again`() {
        state = ProposalsState(emptyList(), ProblemKind.OFFLINE)
        show()
        screen.onAllNodesWithText("Random file").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
        screen.onNodeWithText("Retry").performClick()
        screen.onNodeWithContentDescription("Back").performClick()
        screen.waitForIdle()
        assertEquals(listOf("retry", "back"), done)
    }
}
