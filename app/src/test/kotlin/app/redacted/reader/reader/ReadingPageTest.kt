package app.redacted.reader.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertAll
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.ReaderTheme
import app.redacted.reader.model.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingPageTest : ScreenTest() {
    private var settings by mutableStateOf(ReaderSettings())

    private fun filler(name: String) = List(15) { text("$name $it. " + "It hums. ".repeat(30)) }

    private val article = Article(
        "scp-0000",
        "SCP-0000",
        "https://scpwiki.com/scp-0000",
        blocks = listOf(bold("Special Containment Procedures:")) + filler("Procedure") + bold("Description:") + filler("Word") +
            Block.Collapsible("+ Interview Log", "- Close", filler("Line") + bold("Addendum:") + filler("More")) + filler("Last"),
    )

    private fun open(article: Article = this.article) = StateRestorationTester(screen).apply {
        setContent {
            RedactedTheme {
                ReadingPage("SCP-0000", ReaderState.Shown(article), settings, { settings = it(settings) }, {}, {}, {}, {}, {})
            }
        }
    }

    private fun outline() = screen.onNodeWithContentDescription("Reading settings").performClick().also {
        // The sheet's tab: the bar below the page may say Outline too.
        screen.onNode(hasText("Outline") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()
    }

    private fun isAtTop(text: String) {
        val top = screen.onNode(hasText(text) and isHeading()).assertIsDisplayed().getBoundsInRoot().top
        assertTrue("$text is at $top", top > 50.dp && top < 130.dp)
    }

    @Test
    fun `the outline shows where the reader is, and a jump leads there and back`() {
        val restore = open()
        outline()
        screen.onNodeWithText("You are here").assertIsDisplayed()
        screen.onNodeWithText("Description").assertHeightIsAtLeast(48.dp).performClick()
        isAtTop("Description")
        restore.emulateSavedInstanceStateRestore()
        isAtTop("Description")
        screen.onNodeWithText("Backtrack").assertHeightIsAtLeast(48.dp).performClick()
        isAtTop("Special Containment Procedures")
        screen.onNodeWithText("Backtrack").assertDoesNotExist()
    }

    private var box by mutableStateOf(DpSize(380.dp, 840.dp))
    private var phoneTextScale by mutableFloatStateOf(1f)

    /** The page in a box of [box]'s size, with the phone's text at [phoneTextScale]. */
    private fun openInBox() = StateRestorationTester(screen).apply {
        setContent {
            Box(Modifier.requiredSize(box)) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, phoneTextScale)) {
                    RedactedTheme {
                        ReadingPage("SCP-0000", ReaderState.Shown(article), settings, { settings = it(settings) }, {}, {}, {}, {}, {})
                    }
                }
            }
        }
    }

    /** Scrolls until most of [name]'s paragraph is above the page's top. */
    private fun readMostOf(name: String) {
        val list = screen.onNodeWithTag("article")
        list.performScrollToNode(hasText(name, substring = true))
        val word = screen.onNodeWithText(name, substring = true).getBoundsInRoot()
        val above = word.top - list.getBoundsInRoot().top + (word.bottom - word.top) * 0.85f
        list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, with(screen.density) { above.toPx() }) }
    }

    /** [name]'s paragraph straddles the page's top edge as [readMostOf] left it: about 85% above, the rest showing. */
    private fun straddlesTop(name: String, after: String) {
        val node = screen.onNodeWithText(name, substring = true).fetchSemanticsNode()
        val edge = screen.onNodeWithTag("article").fetchSemanticsNode().positionInRoot.y
        val read = (edge - node.positionInRoot.y) / node.size.height
        assertTrue("$after: ${(read * 100).toInt()}% of $name above the top", read in 0.75f..0.95f)
    }

    @Test
    fun `turning the phone keeps the paragraph at the top, also when most of it was already read`() {
        val restore = openInBox()
        readMostOf("Word 3.")
        straddlesTop("Word 3.", "before the turn")
        box = DpSize(840.dp, 380.dp)
        restore.emulateSavedInstanceStateRestore()
        straddlesTop("Word 3.", "sideways")
        box = DpSize(380.dp, 840.dp)
        restore.emulateSavedInstanceStateRestore()
        straddlesTop("Word 3.", "upright again")
    }

    @Test
    fun `larger text, the reader's or the phone's, keeps the paragraph at the top`() {
        openInBox()
        readMostOf("Word 3.")
        straddlesTop("Word 3.", "before")
        settings = settings.copy(textSize = 26)
        straddlesTop("Word 3.", "the reader's text at 26")
        phoneTextScale = 2f
        straddlesTop("Word 3.", "the phone's text at 200%")
    }

    @Test
    fun `the place is still followed after the page grew taller in the middle of a drag`() {
        val restore = openInBox()
        val list = screen.onNodeWithTag("article")
        list.performTouchInput {
            down(center)
            moveBy(Offset(0f, -300f))
        }
        // The bars go as the reader reads on: the page gets taller under the finger.
        box = DpSize(380.dp, 900.dp)
        screen.waitForIdle()
        list.performTouchInput {
            moveBy(Offset(0f, -300f))
            up()
        }
        readMostOf("Word 8.")
        straddlesTop("Word 8.", "read on")
        restore.emulateSavedInstanceStateRestore()
        straddlesTop("Word 8.", "after the page was built again")
    }

    @Test
    fun `reading on hides the bars, going back up doesn't bring them, a tap in the middle does`() {
        open()
        screen.onNodeWithContentDescription("Reading settings").assertIsDisplayed()
        screen.onNodeWithTag("progress").assertDoesNotExist()
        screen.onNodeWithTag("article").performTouchInput { swipeUp() }
        screen.onNodeWithContentDescription("Reading settings").assertDoesNotExist()
        screen.onNodeWithTag("progress").assertExists()
        screen.onNodeWithTag("article").performTouchInput { swipeDown(startY = centerY - 200f, endY = centerY + 100f) }
        screen.onNodeWithContentDescription("Reading settings").assertDoesNotExist()
        // A tap near the top or the bottom is no tap in the middle.
        screen.onNodeWithTag("article").performTouchInput { click(Offset(centerX, height * 0.1f)) }
        screen.onNodeWithContentDescription("Reading settings").assertDoesNotExist()
        screen.onNodeWithTag("article").performTouchInput { click(center) }
        screen.onNodeWithContentDescription("Reading settings").assertIsDisplayed()
        screen.onNodeWithTag("article").performTouchInput { click(center) }
        screen.onNodeWithContentDescription("Reading settings").assertDoesNotExist()
    }

    @Test
    fun `withheld parts in a row on the page are one card`() {
        open(article.copy(blocks = filler("First") + List(3) { Block.Unsupported("<div></div>", "part $it") } + filler("Last")))
        screen.onNodeWithTag("article").performScrollToNode(hasText("3 SEGMENTS WITHHELD"))
        screen.onAllNodesWithText("WITHHELD", substring = true).assertCountEquals(1)
    }

    private fun item(key: String) = screen.onNodeWithTag("article").fetchSemanticsNode().config[SemanticsProperties.IndexForKey](key)

    @Test
    fun `an open fold's blocks are items of the page's list, so a big fold is never built at once`() {
        open(article.copy(blocks = filler("First") + Block.Collapsible("+ Files", "- Files", filler("Inside")) + filler("Last")))
        screen.onNodeWithTag("article").performScrollToNode(hasText("Files"))
        screen.onNodeWithText("Files").performClick()
        val heading = item("b15")
        assertEquals(heading + 1, item("b15.0"))
        assertEquals(heading + 15, item("b15.14"))
        assertEquals(heading + 16, item("e15/15"))
        // Its text starts where the heading's text starts.
        assertEquals(
            screen.onNodeWithText("Files", useUnmergedTree = true).getBoundsInRoot().left,
            screen.onNodeWithText("Inside 0.", substring = true).getBoundsInRoot().left,
        )
    }

    @Test
    fun `a jump into a fold opens it`() {
        open()
        outline()
        screen.onNodeWithText("Addendum").performClick()
        isAtTop("Addendum")
        screen.onNodeWithText("Backtrack").performClick()
        isAtTop("Special Containment Procedures")
    }

    @Test
    fun `a jump deep into the last fold lands on the section, past where the page ended before it opened`() {
        open(
            article.copy(
                blocks = listOf(bold("Description:")) + filler("Word") +
                    Block.Collapsible("+ Interview Log", "- Close", filler("Line") + bold("Addendum:") + filler("More")),
            ),
        )
        outline()
        screen.onNodeWithText("Addendum").performClick()
        isAtTop("Addendum")
    }

    private val notesTab = hasText("Notes") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    @Test
    fun `a jump into a tab chooses it, and the tab stays chosen in a fold that closes`() {
        val tabs = Block.Tabs(listOf(Tab("Log", filler("Line")), Tab("Notes", filler("Note") + bold("Addendum:") + filler("More"))))
        open(article.copy(blocks = filler("First") + Block.Collapsible("+ Files", "- Files", listOf(tabs)) + filler("Last")))
        outline()
        screen.onNodeWithText("Addendum").performClick()
        isAtTop("Addendum")
        screen.onAllNodes(notesTab).assertAll(isSelected()).assertCountEquals(1)
        // The fold's heading is a row of its own, made when it comes into view.
        screen.onNodeWithTag("article").performScrollToNode(hasText("Files"))
        screen.onNodeWithText("Files").performClick()
        screen.onNodeWithTag("article").performScrollToNode(hasText("Files"))
        screen.onNodeWithText("Files").performClick()
        screen.onAllNodes(notesTab).assertAll(isSelected()).assertCountEquals(1)
    }

    @Test
    fun `Backtrack closes the fold again that the jump opened`() {
        val log = Block.Collapsible(
            "+ Interview Log",
            "- Close",
            List(20) { text("Line $it. " + "It hums. ".repeat(30)) } + bold("Addendum:"),
        )
        open(article.copy(blocks = listOf(log) + filler("Last")))
        screen.onNodeWithTag("article").performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 60f) }
        // Reading on put the bars away; a tap in the middle brings them back.
        screen.onNodeWithTag("article").performTouchInput { click(center) }
        val before = screen.onNodeWithText("Last 0.", substring = true).getBoundsInRoot().top
        outline()
        screen.onNodeWithText("Addendum").performClick()
        isAtTop("Addendum")
        screen.onNodeWithText("Backtrack").performClick()
        screen.waitForIdle()
        assertEquals(before.value, screen.onNodeWithText("Last 0.", substring = true).getBoundsInRoot().top.value, 2f)
    }

    @Test
    fun `at the end, reading on hides the bar too`() {
        open(article.copy(blocks = listOf(bold("Description:")) + filler("Word") + bold("Addendum:")))
        outline()
        screen.onNodeWithText("Addendum").performClick()
        screen.onNodeWithText("min left", substring = true).assertIsDisplayed()
        repeat(2) { screen.onNodeWithTag("article").performTouchInput { swipeUp(startY = centerY) } }
        screen.onNodeWithText("min left", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the page on top decides the color of the clock, also while the one below leaves`() {
        var first by mutableStateOf(true)
        var second by mutableStateOf(false)
        val icons = BarIcons()
        screen.setContent {
            CompositionLocalProvider(LocalBarIcons provides icons) {
                listOf(first to ReaderTheme.DARK, second to ReaderTheme.SEPIA).forEach { (shown, theme) ->
                    if (shown) RedactedTheme { ReadingPage("", ReaderState.Loading, ReaderSettings(theme), {}, {}, {}, {}, {}, {}) }
                }
            }
        }
        assertEquals(false, icons.onLight)
        screen.runOnIdle { second = true }
        assertEquals(true, screen.runOnIdle { icons.onLight })
        screen.runOnIdle { first = false }
        assertEquals(true, screen.runOnIdle { icons.onLight })
        screen.runOnIdle { second = false }
        assertEquals(null, screen.runOnIdle { icons.onLight })
    }

    @Test
    fun `nothing lies over the last button`() {
        open(article.copy(title = "A Tale", blocks = filler("Word").take(3) + bold("Addendum:")))
        screen.onNode(hasText("A Tale") and isHeading() and hasAnyAncestor(hasTestTag("article"))).assertIsDisplayed()
        outline()
        screen.onNode(hasText("Addendum") and hasClickAction()).performClick()
        repeat(2) { screen.onNodeWithTag("article").performTouchInput { swipeUp(startY = centerY) } }
        val button = screen.onNodeWithContentDescription("Back to Site").assertIsDisplayed().getBoundsInRoot()
        assertTrue(screen.onNodeWithText("Backtrack").getBoundsInRoot().top >= button.bottom)
    }

    @Test
    fun `the bar of the place shows when the bars are brought back and hides when reading on`() {
        open()
        val page = screen.onNodeWithTag("article")
        screen.onNodeWithText("min left", substring = true).assertDoesNotExist()
        page.performTouchInput { swipeUp() }
        page.performTouchInput { swipeDown(endY = centerY) }
        screen.onNodeWithText("min left", substring = true).assertDoesNotExist()
        page.performTouchInput { click(center) }
        screen.onNodeWithText("min left", substring = true).assertIsDisplayed()
        page.performTouchInput { swipeUp(startY = centerY) }
        screen.onNodeWithText("min left", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the page takes the color that is picked`() {
        open()
        screen.onNodeWithContentDescription("Reading settings").performClick()
        screen.onNodeWithText("Same as the app").assertHeightIsAtLeast(48.dp).assertIsSelected()
        screen.onNodeWithContentDescription("Sepia").assertHeightIsAtLeast(48.dp).performClick().assertIsSelected()
        assertEquals(ReaderTheme.SEPIA, settings.theme)
        screen.onNodeWithText("Same as the app").performClick()
        screen.waitForIdle()
        assertEquals(null, settings.theme)
    }

    @Test
    fun `a file without sections says so`() {
        open(article.copy(blocks = listOf(text("It hums."))))
        outline()
        screen.onNodeWithText("NO SECTIONS ON FILE").assertIsDisplayed()
    }

    @Test
    fun `the number has room beside the button`() {
        open()
        val name = screen.onNode(hasText("SCP-0000") and isHeading()).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        name.config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
        assertFalse(layouts.single().isLineEllipsized(0))
    }

    @Test
    fun `to the end and to the top, and back from there`() {
        open()
        screen.onAllNodesWithContentDescription("To the end").assertCountEquals(0)
        // The page's middle third brings the bars, and with them the buttons.
        repeat(2) { screen.onNodeWithTag("article").performTouchInput { click(center) } }
        screen.onAllNodesWithContentDescription("To the top").assertCountEquals(0)
        screen.onNodeWithContentDescription("To the end").performClick()
        screen.onNodeWithText("Archive").assertDoesNotExist()
        val site = screen.onNodeWithContentDescription("Back to Site").assertIsDisplayed().getBoundsInRoot()
        val bar = screen.onNodeWithText("Backtrack").getBoundsInRoot()
        assertTrue("the way on ends at ${site.bottom}, the way back begins at ${bar.top}", site.bottom <= bar.top)
        screen.onAllNodesWithContentDescription("To the end").assertCountEquals(0)
        val up = screen.onNodeWithContentDescription("To the top").getBoundsInRoot()
        assertTrue("the way on ends at ${site.bottom}, the button begins at ${up.top}", site.bottom <= up.top)
        screen.onNodeWithContentDescription("To the top").performClick()
        isAtTop("Special Containment Procedures")
        screen.onNodeWithText("Backtrack").performClick()
        screen.onNodeWithContentDescription("Back to Site").assertIsDisplayed()
    }

    @Test
    fun `a jump to the end or the top neither moves the buttons nor makes them blink`() {
        open()
        repeat(2) { screen.onNodeWithTag("article").performTouchInput { click(center) } }
        val place = screen.onNodeWithContentDescription("To the end").getBoundsInRoot().top
        screen.mainClock.autoAdvance = false
        listOf("To the end", "To the top").forEach { said ->
            screen.onNodeWithContentDescription(said).performClick()
            repeat(60) { frame ->
                screen.mainClock.advanceTimeByFrame()
                val buttons = screen.onAllNodes(hasContentDescription("To the ", substring = true))
                val tops = buttons.fetchSemanticsNodes().indices.map { buttons[it].getBoundsInRoot().top }
                assertTrue("$said, frame $frame: no button", tops.isNotEmpty())
                assertEquals("$said, frame $frame: a button elsewhere", emptyList<Dp>(), tops.filter { it != place })
            }
        }
    }

    @Test
    fun `a second tap during a jump, or Backtrack, leaves the buttons steady too`() {
        open()
        repeat(2) { screen.onNodeWithTag("article").performTouchInput { click(center) } }
        screen.onNodeWithContentDescription("To the end").assertExists()
        screen.mainClock.autoAdvance = false
        listOf("To the end" to "To the end", "To the top" to "Backtrack").forEach { (first, second) ->
            screen.onNodeWithContentDescription(first).performClick()
            repeat(80) { frame ->
                if (frame == 10) screen.onNode(hasContentDescription(second) or hasText(second)).performClick()
                screen.mainClock.advanceTimeByFrame()
                val shown = screen.onAllNodes(hasContentDescription("To the ", substring = true)).fetchSemanticsNodes().size
                assertTrue("$first, then $second, frame $frame: no button", shown > 0)
            }
        }
    }
}
