package app.redacted.reader.reader

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Section
import app.redacted.reader.model.Tab
import app.redacted.reader.model.TableCell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tabs in the reader all look and work alike: the chosen one joined to its panel, the others darker sheets behind. */
class FileTabsTest : ScreenTest() {
    private val sections = listOf(Section("Description", listOf(0)), Section("Addendum", listOf(1)))

    private fun tabsOnScreen() = screen.onAllNodesWithTag(FILE_TAB, useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun `tabs of the page, the clipping switch and the sheet are the same tabs`() {
        screen.setContent {
            RedactedTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    BlockView(Block.Tabs(listOf(Tab("Log", listOf(text("It hums."))), Tab("Notes", listOf(text("Twice."))))), actions())
                    BlockView(Block.Clipping(words("The Evening Lamp"), body = listOf(text("Seen again."))), actions())
                    Column(Modifier.fillMaxWidth()) { SheetContent(SheetTab.OUTLINE, {}, sections, sections[0], {}, ReaderSettings()) {} }
                }
            }
        }
        assertEquals("two, two and the four of the sheet", 8, tabsOnScreen())
    }

    @Test
    fun `a screen reader hears each as a tab, and which one is chosen`() {
        screen.setContent {
            RedactedTheme {
                BlockView(Block.Tabs(listOf(Tab("Log", listOf(text("It hums."))), Tab("Notes", listOf(text("Twice."))))), actions())
            }
        }
        val isTab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        screen.onNodeWithText("Log").assert(isTab).assertIsSelected()
        screen.onNodeWithText("Notes, not opened").assert(isTab).assertIsNotSelected().performClick()
        screen.onNodeWithText("Notes").assertIsSelected()
        screen.onNodeWithText("Twice.").assert(hasText("Twice."))
    }

    @Test
    fun `the sheet has its tabs at the top and no title under them`() {
        screen.setContent {
            RedactedTheme { Column(Modifier.fillMaxWidth()) { SheetContent(SheetTab.OUTLINE, {}, sections, sections[0], {}, ReaderSettings()) {} } }
        }
        assertEquals(0, screen.onAllNodes(isHeading() and hasText("Outline")).fetchSemanticsNodes().size)
        val tab = screen.onNodeWithText("Outline").fetchSemanticsNode().boundsInRoot
        val first = screen.onNodeWithText("Description").fetchSemanticsNode().boundsInRoot
        assertTrue("the tabs come first", tab.bottom <= first.top)
    }

    private fun columns() = Block.Tabs(
        listOf(
            Tab("Tales", listOf(Block.ListBlock(false, listOf(listOf(text("The Lamp")))))),
            Tab("Files", listOf(Block.ListBlock(false, listOf(listOf(text("The Door")))))),
        ),
        columns = true,
    )

    @Test
    fun `lists side by side are tabs, and a swipe moves to the next and back`() {
        screen.setContent { RedactedTheme { Column(Modifier.width(360.dp)) { BlockView(columns(), actions()) } } }
        screen.onNodeWithText("The Lamp").performTouchInput { swipeLeft() }
        screen.onNodeWithText("The Door").assertExists()
        screen.onNodeWithText("Files").assertIsSelected()
        screen.onNodeWithText("The Door").performTouchInput { swipeRight() }
        screen.onNodeWithText("The Lamp").assertExists()
    }

    @Test
    fun `a swipe on the page's own tabs does nothing`() {
        screen.setContent { RedactedTheme { Column(Modifier.width(360.dp)) { BlockView(columns().copy(columns = false), actions()) } } }
        screen.onNodeWithText("The Lamp").performTouchInput { swipeLeft() }
        screen.onNodeWithText("The Lamp").assertExists()
    }

    private fun row(name: String) = listOf(TableCell(listOf(text(name))), TableCell(listOf(text("Score"))))

    @Test
    fun `a long list side by side shows its first five, and Show all the rest`() {
        val long = Block.Tabs(
            listOf(
                Tab(
                    "Files",
                    listOf(
                        Block.Table(
                            (1..9).map {
                                row("Lamp $it")
                            },
                        ),
                    ),
                ),
                Tab("Tales", listOf(Block.ListBlock(false, (1..7).map { listOf(text("Tale $it")) }))),
            ),
            columns = true,
        )
        screen.setContent { RedactedTheme { Column(Modifier.width(360.dp)) { BlockView(long, actions()) } } }
        screen.onNodeWithText("Lamp 5").assertExists()
        screen.onNodeWithText("Lamp 6").assertDoesNotExist()
        // A plain list, never a card of its own.
        screen.onNodeWithText("Expand table", substring = true).assertDoesNotExist()
        screen.onNodeWithText("Show all 9").performClick()
        screen.onNodeWithText("Lamp 9").assertExists()
        screen.onNodeWithText("Show all", substring = true).assertDoesNotExist()
        screen.onNodeWithText("Tales").performClick()
        screen.onNodeWithText("Tale 6").assertDoesNotExist()
        screen.onNodeWithText("Show all 7").assertExists()
    }

    @Test
    fun `a list shown whole closes again from its end, and the reader is back at its start`() {
        val long = Block.Tabs(listOf(Tab("Files", listOf(Block.Table((1..40).map { row("Lamp $it") }))), columns().tabs[0]), columns = true)
        screen.setContent {
            RedactedTheme {
                Column(Modifier.width(360.dp).height(500.dp).verticalScroll(rememberScrollState())) {
                    BlockView(text("Before"), actions())
                    BlockView(long, actions())
                    repeat(40) { BlockView(text("After $it"), actions()) }
                }
            }
        }
        screen.onNodeWithText("Show less").assertDoesNotExist()
        screen.onNodeWithText("Show all 40").performClick()
        screen.onNodeWithText("Show less").performScrollTo().performClick()
        screen.waitForIdle()
        screen.onNodeWithText("Lamp 40").assertDoesNotExist()
        screen.onNodeWithText("Lamp 1").assertIsDisplayed()
        screen.onNodeWithText("Show all 40").assertIsDisplayed()
    }

    @Test
    fun `a pressed tab tints only the tab, not the finger-high box around it`() {
        screen.setContent {
            RedactedTheme {
                CompositionLocalProvider(LocalIndication provides SolidPress) {
                    Column(Modifier.width(360.dp)) { BlockView(Block.Clipping(words("The Evening Lamp"), body = listOf(text("Seen again."))), actions()) }
                }
            }
        }
        val tab = screen.onAllNodesWithTag(FILE_TAB, useUnmergedTree = true)[1]
        val shape = tab.fetchSemanticsNode().boundsInRoot
        val touch = screen.onNodeWithText("Plain").fetchSemanticsNode().boundsInRoot
        assertTrue("the touch box is taller than the tab: $touch, $shape", touch.height > shape.height)
        assertEquals(0, screen.tintOutside(screen.onNodeWithText("Plain"), touch, shape))
    }
}
