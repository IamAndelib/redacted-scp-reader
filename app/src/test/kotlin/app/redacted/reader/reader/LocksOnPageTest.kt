package app.redacted.reader.reader

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.Footnote
import app.redacted.reader.model.Passcode
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Span
import org.junit.Test

/** A file with a lock keeps what is behind it to itself, everywhere on the page. */
class LocksOnPageTest : ScreenTest() {
    private fun named(name: String, note: Int) = Block.Paragraph(listOf(Span.Bold(listOf(Span.Text(name))), Span.Text(" It hums."), Span.FootnoteRef(note)))

    private val article = Article(
        "scp-0000",
        "SCP-0000",
        "https://scpwiki.com/scp-0000",
        blocks = listOf(
            named("Description:", 1),
            Block.Collapsible("", "", listOf(named("Addendum:", 2)), passcode = Passcode("LAMP")),
            Block.Footnotes(listOf(Footnote(1, words("Only at night.")), Footnote(2, words("Someone hums back.")))),
        ),
    )

    private fun open() = screen.setContent {
        RedactedTheme { ReadingPage("SCP-0000", ReaderState.Shown(article), ReaderSettings(), {}, {}, {}, {}, {}, {}) }
    }

    private fun unlock() {
        screen.onNodeWithContentDescription("Passcode").performTextInput("lamp")
        screen.onNodeWithText("Enter").performClick()
    }

    @Test
    fun `the notes of a locked part stay redacted until it is open`() {
        open()
        screen.onNodeWithText("1 note · 1 redacted", ignoreCase = true).assertIsDisplayed()
        screen.onNodeWithText("Footnotes").performClick()
        screen.onNodeWithText("Only at night.").assertIsDisplayed()
        screen.onAllNodesWithText("Someone hums back.").assertCountEquals(0)
        unlock()
        screen.onNodeWithText("2 notes", ignoreCase = true).assertExists()
        screen.onNodeWithText("Someone hums back.").assertExists()
    }

    private fun outline() {
        screen.onNodeWithContentDescription("Reading settings").performClick()
        screen.onNode(hasText("Outline") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()
    }

    private val inOutline = SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected).not() and hasText("Addendum")

    @Test
    fun `the outline names no section of a locked part`() {
        open()
        outline()
        screen.onAllNodes(inOutline).assertCountEquals(0)
    }

    @Test
    fun `once open, the outline names them`() {
        open()
        unlock()
        val before = screen.onAllNodes(inOutline).fetchSemanticsNodes().size
        outline()
        screen.onAllNodes(inOutline).assertCountEquals(before + 1)
    }
}
