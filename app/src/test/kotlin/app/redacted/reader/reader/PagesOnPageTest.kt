package app.redacted.reader.reader

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Span
import app.redacted.reader.model.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The pages behind an article's tabs, and the line that opens its outline. */
class PagesOnPageTest : ScreenTest() {
    private val reached = mutableListOf<ReachedPlace>()

    private fun long(name: String) = List(12) { text("$name $it. " + "It hums. ".repeat(30)) }

    private val tabs = Block.Tabs(listOf(Tab("Lamps", long("Lamp")), Tab("Rooms", long("Room")), Tab("Staff", listOf(text("Nobody.")))))

    private fun open(vararg blocks: Block) = screen.setContent {
        RedactedTheme {
            ArticleView(
                Article("scp-0000", "SCP-0000", "https://scpwiki.com/scp-0000", blocks = blocks.toList()),
                ReaderSettings(), {}, {}, {}, {}, {}, null, onReached = { reached += it },
            ) { sheet = it }
        }
    }

    private var sheet: SheetTab? = null

    @Test
    fun `the next page waits at the end of this one, and begins at its top`() {
        open(*long("Before").toTypedArray(), tabs)
        screen.onNodeWithTag("article").performScrollToNode(hasText("PAGES"))
        screen.onNodeWithText("1 OF 3 OPENED").assertIsDisplayed()
        // One row holds the whole page: up to its end by hand.
        repeat(40) {
            if (!isShown("NEXT PAGE")) screen.onNodeWithTag("article").performTouchInput { swipeUp(durationMillis = 400) }
        }
        next()
        screen.waitForIdle()
        screen.onNodeWithText("2 OF 3 OPENED").assertIsDisplayed()
        screen.onNodeWithText("Room 0.", substring = true).assertIsDisplayed()
    }

    @Test
    fun `from a long second page, the next one opens at its top too`() {
        open(tabs.copy(tabs = tabs.tabs.take(2) + Tab("Staff", long("Clerk"))))
        for ((page, name) in listOf(2 to "Room 0.", 3 to "Clerk 0.")) {
            repeat(40) {
                if (!isShown("NEXT PAGE")) screen.onNodeWithTag("article").performTouchInput { swipeUp(durationMillis = 400) }
            }
            next()
            screen.waitForIdle()
            screen.onNodeWithText("$page OF 3 OPENED").assertIsDisplayed()
            screen.onNodeWithText(name, substring = true).assertIsDisplayed()
        }
    }

    @Test
    fun `a link to another page opens it, and Backtrack comes back to this one`() {
        val see = Block.Paragraph(listOf(Span.Text("For more, see "), Span.Link("#staff", listOf(Span.Text("the staff"))), Span.Text(".")))
        val staff = Block.Paragraph(listOf(Span.Text("Clerk 0.", listOf("staff"))))
        open(Block.Tabs(listOf(Tab("Lamps", listOf(see)), Tab("Rooms", long("Room")), Tab("Staff", listOf(staff) + long("Clerk")))))
        screen.onNodeWithText("For more, see the staff.").performFirstLinkClick()
        screen.waitForIdle()
        screen.onNodeWithText("Staff").assertIsSelected()
        screen.onNodeWithText("Clerk 0.").assertIsDisplayed()
        screen.onNodeWithText("Backtrack").performClick()
        screen.waitForIdle()
        screen.onNodeWithText("Lamps").assertIsSelected()
        screen.onNodeWithText("For more, see the staff.").assertIsDisplayed()
    }

    private fun isShown(words: String) = screen.onAllNodesWithText(words, substring = true).fetchSemanticsNodes().any { it.boundsInWindow.run { height > 0f && top < 1_000_000f } }

    @Test
    fun `turning the page counts it, and stops at the last`() {
        open(Block.Tabs(tabs.tabs.map { it.copy(blocks = listOf(text("In ${it.title}."))) }))
        screen.onNodeWithText("Rooms, not opened").assertExists()
        next()
        screen.onNodeWithText("In Rooms.").assertIsDisplayed()
        screen.onNodeWithText("2 OF 3 OPENED").assertIsDisplayed()
        next()
        screen.onNodeWithText("Staff").assertIsSelected()
        screen.onNodeWithText("3 OF 3 OPENED").assertIsDisplayed()
        screen.onNodeWithText("NEXT PAGE", substring = true).assertDoesNotExist()
        assertEquals(listOf("tab:0=2", "seen:0.0", "seen:0.1", "seen:0.2"), reached.last().folds)
    }

    private fun next() = screen.onNodeWithText("NEXT PAGE", substring = true).performClick()

    @Test
    fun `lists side by side count no pages`() {
        open(tabs.copy(columns = true))
        screen.onNodeWithText("PAGES").assertDoesNotExist()
        screen.onNodeWithText("NEXT PAGE", substring = true).assertDoesNotExist()
        screen.onNodeWithText("Rooms").assertExists()
    }

    @Test
    fun `where the page has its table of contents, one tap opens the outline`() {
        open(Block.Contents, bold("Description:"), text("It hums."), bold("Addendum:"))
        screen.onNodeWithText("2 sections").assertIsDisplayed()
        screen.onNodeWithText("Outline").performClick()
        screen.waitForIdle()
        assertEquals(SheetTab.OUTLINE, sheet)
        assertTrue(screen.onNodeWithText("Outline").getBoundsInRoot().left < 60.dp)
    }
}
