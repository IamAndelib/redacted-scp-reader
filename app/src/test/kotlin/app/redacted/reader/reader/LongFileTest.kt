package app.redacted.reader.reader

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.ReaderSettings
import org.junit.Test

/** A file that takes hours. */
class LongFileTest : ScreenTest() {
    private fun open(sections: Int, wordsEach: Int) = screen.setContent {
        val blocks = (1..sections).flatMap { listOf(Block.Heading(2, words("Night $it")), text("lamp ".repeat(wordsEach))) }
        RedactedTheme {
            val article = Article("scp-0000", "SCP-0000", "https://scpwiki.com/scp-0000", blocks = blocks)
            ReadingPage("SCP-0000", ReaderState.Shown(article), ReaderSettings(), {}, {}, {}, {}, {}, {})
        }
    }

    private fun outlineAt(section: String) {
        screen.onNodeWithTag("article").performScrollToNode(hasText(section))
        screen.onNodeWithTag("article").performClick()
        screen.waitForIdle()
        if (screen.onAllNodes(hasText("Outline")).fetchSemanticsNodes().isEmpty()) screen.onNodeWithTag("article").performClick()
        screen.onNodeWithText("Outline").performClick()
    }

    @Test
    fun `its outline says how long each section takes, and opens where the reader is`() {
        open(sections = 40, wordsEach = 1200)
        outlineAt("Night 30")
        screen.onNodeWithText("40 sections · ", substring = true).assertExists()
        val here = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "You are here")
        screen.onNode(here).assertIsDisplayed()
        screen.onNode(here).assert(hasText("5 min"))
    }

    @Test
    fun `a short one's outline stays as it is`() {
        open(sections = 3, wordsEach = 300)
        outlineAt("Night 1")
        screen.onNodeWithText("You are here").assertIsDisplayed()
        screen.onNodeWithText("3 sections", substring = true).assertDoesNotExist()
    }
}
