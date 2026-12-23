package app.redacted.reader.record

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.data.LogEntry
import app.redacted.reader.data.Progress
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.site.SitePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecordPagesTest : ScreenTest() {
    private var state by mutableStateOf<RecordState?>(null)
    private val taps = mutableListOf<String>()

    private fun site() = screen.setContent {
        // As when the reader comes back to it from a file.
        key(state) {
            RedactedTheme { SitePage(state, { taps += "last" }, { taps += "query" }, { taps += "resume $it" }, { slug, _ -> taps += "open $slug" }) }
        }
    }

    private fun log() = screen.setContent {
        RedactedTheme { LogPage(state, Today, { slug, _ -> taps += "open $slug" }) { taps += "clear" } }
    }

    private fun said(vararg words: String) = screen.onNode(
        SemanticsMatcher("says ${words.toList()}") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty().let { all -> words.all { it in all } }
        },
    )

    @Test
    fun `the site page goes on with the last file that isn't finished`() {
        site()
        state = madeUpRecord()
        screen.onNode(hasText("RESUME FILE") and hasText("Description · 4 min left")).assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        screen.waitUntil { taps.isNotEmpty() }
        assertEquals(listOf("resume scp-006"), taps)
        // The file above isn't on the shelf a second time.
        said("SCP-006").assertDoesNotExist()
        said("SCP-011").assertIsDisplayed()
        state = madeUpRecord(MadeUpLog.map { it.copy(progress = Progress.Finished) })
        screen.onNodeWithText("RESUME FILE").assertDoesNotExist()
        said("SCP-006").assertIsDisplayed()
    }

    @Test
    fun `looking at a summary doesn't make a file one to go on with`() {
        assertNull(RecordState(madeUpRecord().stacks, MadeUpLog.filter { it.progress == null }).unfinished)
        assertEquals("a-quiet-tale", madeUpRecord(MadeUpLog.drop(1)).unfinished?.slug)
    }

    @Test
    fun `on the first day the site page and the log say so`() {
        site()
        screen.onNodeWithText("NO FILE OPEN").assertDoesNotExist()
        state = madeUpRecord(emptyList())
        screen.onNodeWithText("NO FILE OPEN").assertIsDisplayed()
        screen.onNodeWithText("Last opened").assertDoesNotExist()
    }

    @Test
    fun `the log is by day, and says how far each file was read`() {
        state = madeUpRecord()
        log()
        listOf("TODAY", "YESTERDAY", "DECEMBER 20", "OCTOBER 31, 2025", "EARLIER").forEach { screen.onNodeWithText(it).assertIsDisplayed() }
        said("SCP-006", "4 min left").performClick()
        said("SCP-011", "finished").assertIsDisplayed()
        assertEquals(listOf("open scp-006"), taps)
    }

    @Test
    fun `the log is cleared only after a question`() {
        state = madeUpRecord()
        log()
        screen.onNodeWithText("Clear history").performClick()
        screen.onNodeWithText("Keep").performClick()
        screen.waitForIdle()
        assertEquals(emptyList<String>(), taps)
        screen.onNodeWithText("Clear history").performClick()
        screen.onNodeWithText("Clear").performClick()
        screen.waitForIdle()
        assertEquals(listOf("clear"), taps)
        state = madeUpRecord(emptyList())
        screen.onNodeWithText("NOTHING ON RECORD").assertIsDisplayed()
        screen.onNodeWithText("Clear history").assertDoesNotExist()
    }

    @Test
    fun `a file of another wiki is on the shelf and on the log, with its site`() {
        val outside = LogEntry("scp-int.wikidot.com/scp-aa-000", null, MadeUpLog[0].time)
        log()
        state = madeUpRecord(listOf(outside))
        said("SCP-AA-000", "scp-int.wikidot.com").assertIsDisplayed().performClick()
        assertEquals(listOf("open scp-int.wikidot.com/scp-aa-000"), taps)
        assertEquals(listOf("SCP-AA-000"), state!!.stacks.last.map { it.title })
        assertNull(state!!.unfinished)
    }
}
