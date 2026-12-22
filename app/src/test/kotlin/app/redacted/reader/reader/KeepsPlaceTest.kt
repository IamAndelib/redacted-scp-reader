package app.redacted.reader.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.data.Progress
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.ArticleText
import app.redacted.reader.model.Block
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Tab
import app.redacted.reader.query.FakeRecord
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** From the page to the record and back: what the reader sees at the top comes back. */
class KeepsPlaceTest : ScreenTest() {
    private val record = FakeRecord()
    private var settings by mutableStateOf(ReaderSettings())
    private var visit by mutableStateOf(0)
    private var shown by mutableStateOf<ReaderState>(ReaderState.Loading)

    private fun lines(name: String, count: Int = 30) = List(count) { text("$name $it hums. " + "The lamp of $name $it burned. ".repeat(12)) }

    private fun article(blocks: List<Block>) = Article("scp-0000", "SCP-0000", "https://scpwiki.com/scp-0000", blocks = blocks)

    private lateinit var progress: ReadingProgress

    /** As opening the file anew: nothing is left but the record. */
    private fun visit(blocks: List<Block>) {
        progress = ReadingProgress(record, Background(), "scp-0000")
        shown = runBlocking {
            record.open("scp-0000", null)
            article(blocks).let { ReaderState.Shown(it, progress.resume(it)) }
        }
        visit++
        screen.waitForIdle()
    }

    private fun start() = screen.setContent {
        RedactedTheme {
            key(visit) {
                ReadingPage("SCP-0000", shown, settings, {}, {}, {}, {}, {}, {}, onReached = { runBlocking { progress.reached(it) } })
            }
        }
    }

    private fun topOf(words: String) = screen.onNode(hasText(words, substring = true)).assertIsDisplayed().getBoundsInRoot().top

    @Test
    fun `the page opens where it was left, to the line`() {
        start()
        val blocks = lines("Shelf")
        visit(blocks)
        screen.onNodeWithTag("article").performTouchInput { swipeUp() }
        screen.onNodeWithTag("article").performTouchInput { swipeUp() }
        screen.waitForIdle()
        val resume = runBlocking { ReadingProgress(record, Background(), "scp-0000").resume(article(blocks)) }!!
        val words = "Shelf ${resume.path.single()} hums."
        val before = topOf(words)
        visit(blocks)
        // The bar at the top went away while reading, and is there again.
        assertTrue("$before, then ${topOf(words)}", topOf(words) - before in (-2).dp..62.dp)
    }

    @Test
    fun `lines that were added above don't move the reader`() {
        start()
        val blocks = lines("Shelf")
        visit(blocks)
        screen.onNodeWithTag("article").performScrollToNode(hasText("Shelf 14 hums.", substring = true))
        screen.waitForIdle()
        val path = runBlocking { record.mark("scp-0000") }!!.path.single()
        visit(lines("New") + blocks)
        topOf("Shelf $path hums.")
    }

    @Test
    fun `inside a fold and in a tab the place comes back too`() {
        start()
        val fold = Block.Collapsible("+ Log", "- Close", lines("Shelf"))
        val tabs = Block.Tabs(listOf(Tab("One", lines("First", 2)), Tab("Two", lines("Boat", 9))))
        val blocks = lines("Before", 3) + fold + tabs + lines("Last")
        for ((place, words) in listOf(
            ReachedPlace(listOf(3, 12), 0f, listOf("3"), false) to "Shelf 12 hums.",
            ReachedPlace(listOf(4, 1), 0.02f, listOf("tab:4=1"), false) to "Boat 0 hums.",
        )) {
            visit(blocks)
            runBlocking { progress.reached(place) }
            visit(blocks)
            topOf(words)
            visit(lines("New", 4) + blocks)
            topOf(words)
        }
    }

    @Test
    fun `at the end the file is finished, and opens at its start`() {
        start()
        val blocks = lines("Shelf")
        visit(blocks)
        screen.onNodeWithTag("article").performScrollToNode(hasText("Shelf 29", substring = true))
        repeat(4) { screen.onNodeWithTag("article").performTouchInput { swipeUp() } }
        screen.waitForIdle()
        assertEquals(true, record.log.value.single().progress?.isFinished)
        assertNull(runBlocking { record.mark("scp-0000") })
        visit(blocks)
        topOf("Shelf 0 hums.")
    }

    @Test
    fun `when Android closed the app and the text is a newer one by now, the words come back, not the row`() {
        val blocks = lines("Shelf")
        val mark = ArticleText(blocks).mark(listOf(14), 0f)
        val tester = StateRestorationTester(screen)
        var state by mutableStateOf<ReaderState>(ReaderState.Shown(article(blocks), version = 1))
        tester.setContent {
            RedactedTheme { ReadingPage("SCP-0000", state, settings, {}, {}, {}, {}, {}, {}) }
        }
        screen.onNodeWithTag("article").performScrollToNode(hasText("Shelf 14 hums.", substring = true))
        screen.waitForIdle()
        val changed = lines("New") + blocks
        runBlocking {
            record.open("scp-0000", null)
            record.read("scp-0000", Progress(50, 3), mark)
            val resume = ReadingProgress(record, Background(), "scp-0000").resume(article(changed))
            state = ReaderState.Shown(article(changed), resume, version = 2)
        }
        tester.emulateSavedInstanceStateRestore()
        topOf("Shelf 14 hums.")
    }

    @Test
    fun `the end peeking in below the text finishes nothing`() {
        start()
        val blocks = lines("Shelf")
        visit(blocks)
        screen.onNodeWithTag("article").performScrollToNode(hasText("Shelf 25 hums.", substring = true))
        screen.waitForIdle()
        // Up to where the last lines are read and what closes the file only just shows.
        while (screen.onAllNodesWithText("File closed").fetchSemanticsNodes().isEmpty()) {
            screen.onNodeWithTag("article").performTouchInput { swipeUp(startY = 700f, endY = 600f, durationMillis = 400) }
        }
        screen.waitForIdle()
        assertEquals(false, record.log.value.single().progress?.isFinished)
        assertTrue(runBlocking { record.mark("scp-0000") } != null)
    }

    @Test
    fun `a page that only comes back on the screen doesn't undo what was read of the file since`() {
        val blocks = lines("Shelf")
        val tester = StateRestorationTester(screen)
        progress = ReadingProgress(record, Background(), "scp-0000")
        runBlocking {
            record.open("scp-0000", null)
            progress.resume(article(blocks))
        }
        tester.setContent {
            RedactedTheme {
                ReadingPage(
                    "SCP-0000", ReaderState.Shown(article(blocks)), settings, {}, {}, {}, {}, {}, {},
                    onReached = { runBlocking { progress.reached(it) } },
                )
            }
        }
        screen.onNodeWithTag("article").performScrollToNode(hasText("Shelf 14 hums.", substring = true))
        screen.waitForIdle()
        // Opened once more by a link, and read to its end there.
        runBlocking { record.read("scp-0000", Progress.Finished, null) }
        tester.emulateSavedInstanceStateRestore()
        screen.waitForIdle()
        assertEquals(Progress.Finished, record.log.value.single().progress)
        // Read on here, this place counts again.
        screen.onNodeWithTag("article").performTouchInput { swipeUp() }
        screen.waitForIdle()
        assertEquals(false, record.log.value.single().progress?.isFinished)
    }
}
