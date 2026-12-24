package app.redacted.reader.reader

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Span
import app.redacted.reader.model.Tab
import kotlinx.coroutines.runBlocking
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
        screen.onNodeWithTag("article").performScrollToNode(hasText("Lamps"))
        // One row holds the whole page: up to its end by hand.
        repeat(40) {
            if (!isShown("NEXT PAGE")) screen.onNodeWithTag("article").performTouchInput { swipeUp(durationMillis = 400) }
        }
        opened(1)
        next()
        screen.waitForIdle()
        screen.onNodeWithText("Rooms").assertIsSelected().assertIsDisplayed()
        screen.onNodeWithText("Room 0.", substring = true).assertIsDisplayed()
    }

    @Test
    fun `from a long second page, the next one opens at its top too`() {
        open(tabs.copy(tabs = tabs.tabs.take(2) + Tab("Staff", long("Clerk"))))
        for ((title, name) in listOf("Rooms" to "Room 0.", "Staff" to "Clerk 0.")) {
            repeat(40) {
                if (!isShown("NEXT PAGE")) screen.onNodeWithTag("article").performTouchInput { swipeUp(durationMillis = 400) }
            }
            next()
            screen.waitForIdle()
            screen.onNodeWithText(title).assertIsSelected().assertIsDisplayed()
            screen.onNodeWithText(name, substring = true).assertIsDisplayed()
        }
    }

    @Test
    fun `at the end of a very long page the next one still opens, and its tab comes into view`() {
        val scroll = ScrollState(0)
        val pages = listOf("The first of the lamps", "The second of the lamps", "The third of the lamps", "The last of the lamps").map { Tab(it, List(6) { long("Lamp") }.flatten()) }
        screen.setContent {
            RedactedTheme { Column(Modifier.width(360.dp).verticalScroll(scroll)) { BlockView(Block.Tabs(pages), BlockActions({}, {})) } }
        }
        for (page in pages.drop(1)) {
            screen.runOnIdle { runBlocking { scroll.scrollTo(scroll.maxValue) } }
            assertTrue("long enough: ${scroll.maxValue}", scroll.maxValue > 20_000)
            next()
            screen.runOnIdle { runBlocking { scroll.scrollTo(0) } }
            screen.onNodeWithText(page.title).assertIsSelected().assertIsDisplayed()
        }
    }

    @Test
    fun `in a right-to-left language the open page's tab is in view too`() {
        val pages = listOf("The first of the lamps", "The second of the lamps", "The third of the lamps").map { Tab(it, listOf(text("It burned all night."))) }
        screen.setContent {
            RedactedTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(Modifier.width(360.dp).verticalScroll(rememberScrollState())) { BlockView(Block.Tabs(pages), BlockActions({}, {})) }
                }
            }
        }
        screen.onNodeWithText(pages[0].title).assertIsSelected().assertIsDisplayed()
        for (page in pages.drop(1)) {
            screen.onNodeWithText("NEXT PAGE", substring = true).performScrollTo().performClick()
            screen.onNode(hasText(page.title) and isSelected()).assertIsDisplayed()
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
        opened(2)
        next()
        screen.onNodeWithText("Staff").assertIsSelected()
        screen.onNodeWithText("OPENED", substring = true).assertDoesNotExist()
        screen.onNodeWithText("NEXT PAGE", substring = true).assertDoesNotExist()
        assertEquals(listOf("tab:0=2", "seen:0.0", "seen:0.1", "seen:0.2"), reached.last().folds)
    }

    @Test
    fun `the last page says when others are still unopened`() {
        open(Block.Tabs(tabs.tabs.map { it.copy(blocks = listOf(text("In ${it.title}."))) }))
        screen.onNodeWithText("Staff, not opened").performClick()
        opened(2)
        screen.onNodeWithText("NEXT PAGE", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the tabs are low, but a finger just above or under them still hits them`() {
        open(Block.Tabs(tabs.tabs.map { it.copy(blocks = listOf(text("In ${it.title}."))) }))
        val low = screen.onNodeWithText("Rooms, not opened").fetchSemanticsNode()
        with(screen.density) {
            assertTrue("${low.size.height.toDp()} high", low.size.height.toDp() < 34.dp)
            screen.onNodeWithText("Rooms, not opened").performTouchInput { click(Offset(centerX, bottom + 5.dp.toPx())) }
            screen.onNodeWithText("Rooms").assertIsSelected()
            screen.onNodeWithText("Staff, not opened").performTouchInput { click(Offset(centerX, top - 5.dp.toPx())) }
            screen.onNodeWithText("Staff").assertIsSelected()
        }
    }

    private fun opened(count: Int) = screen.onNodeWithText("$count OF 3 OPENED", substring = true).assertIsDisplayed()

    private fun next() = screen.onNodeWithText("NEXT PAGE", substring = true).performClick()

    @Test
    fun `lists side by side count no pages`() {
        open(tabs.copy(columns = true))
        screen.onNodeWithText("OPENED", substring = true).assertDoesNotExist()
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
