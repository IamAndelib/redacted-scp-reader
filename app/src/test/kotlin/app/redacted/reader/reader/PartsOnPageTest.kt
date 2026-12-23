package app.redacted.reader.reader

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Span
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Test

/** A file the wiki gives in several parts, read as one. */
class PartsOnPageTest : ScreenTest() {
    private val long = (1..30).map { text("Night $it was quiet, and the lamp hummed on in its row of lamps.") }
    private val on = Block.Paragraph(listOf(Span.Link("/scp-0000/offset/1", words("Next iteration"))))
    private val other = Block.Paragraph(listOf(Span.Link("/scp-0000/offset/4", words("Another look"))))
    private val web = mutableListOf<String>()

    private fun open(blocks: List<Block>, onRetrieve: suspend () -> Unit = {}) = screen.setContent {
        RedactedTheme {
            val article = Article("scp-0000", "SCP-0000", "https://scpwiki.com/scp-0000", blocks = blocks)
            ReadingPage("SCP-0000", ReaderState.Shown(article), ReaderSettings(), {}, {}, {}, {}, { web += it }, {}, onRetrieve = onRetrieve)
        }
    }

    @Test
    fun `a link to a part goes to where it begins on this page`() {
        open(listOf(on) + long + Block.Part(2, 2) + text("The glass broke.") + long)
        screen.onNodeWithText("Next iteration").performTouchInput { click(centerLeft + Offset(20f, 0f)) }
        screen.waitForIdle()
        screen.onNodeWithText("PART 2 OF 2").assertIsDisplayed()
        screen.onNodeWithText("The glass broke.").assertIsDisplayed()
        assertEquals(emptyList<String>(), web)
    }

    @Test
    fun `a link to a part that isn't on this page opens it as the wiki has it`() {
        open(listOf(other) + long)
        screen.onNodeWithText("Another look").performTouchInput { click(centerLeft + Offset(20f, 0f)) }
        assertEquals(listOf("https://scp-wiki.wikidot.com/scp-0000/offset/4"), web)
    }

    @Test
    fun `a missing part says so and can be asked for again`() {
        val answer = CompletableDeferred<Unit>()
        var asked = 0
        open(long + Block.Part(2, 2, missing = true)) {
            asked++
            answer.await()
        }
        screen.onNodeWithTag("article").performScrollToNode(hasText("PART 2 NOT RETRIEVED"))
        screen.onNodeWithText("Retry").assertHeightIsAtLeast(48.dp).performClick()
        screen.onNodeWithText("Retrieving…").performClick()
        screen.waitForIdle()
        assertEquals(1, asked)
        answer.complete(Unit)
        screen.onNodeWithText("Retry").assertIsDisplayed()
    }
}
