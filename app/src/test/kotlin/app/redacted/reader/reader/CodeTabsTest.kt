package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeTabsTest : ScreenTest() {
    private fun show(block: Block) = screen.setContent { RedactedTheme { Column(Modifier.width(360.dp)) { BlockView(block, actions()) } } }

    @Test
    fun `a long line of code wraps within the page, nothing slides sideways`() {
        val line = "if (lamp.hums && nobody.listens) { room.seal(); log.write(\"sealed\") }"
        show(Block.Code("$line\nend"))
        val code = screen.onNodeWithText("end", substring = true, useUnmergedTree = true).getBoundsInRoot()
        assertTrue("$code", code.right <= 360.dp)
        // More than the two lines typed: the long one wrapped.
        assertTrue("$code", code.bottom - code.top > 45.dp)
        assertEquals(
            0,
            screen.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)).fetchSemanticsNodes().size,
        )
    }

    @Test
    fun `a row of tabs wider than the page fades out at the side with more`() {
        show(Block.Tabs((1..8).map { Tab("Section $it", listOf(text("Part $it."))) }))
        val picture = screen.onRoot().captureToImage().asAndroidBitmap()
        val tab = screen.onAllNodesWithTag(FILE_TAB, useUnmergedTree = true)[0].fetchSemanticsNode().boundsInRoot
        val x = with(screen.density) { 360.dp.toPx() }.toInt() - 3
        // What lies under the tabs there: their strip.
        val ground = picture.getPixel(x, tab.top.toInt() - 2)
        val edge = picture.getPixel(x, tab.center.y.toInt())
        val apart = listOf(16, 8, 0).maxOf { kotlin.math.abs((ground shr it and 255) - (edge shr it and 255)) }
        assertTrue("the edge is ${Integer.toHexString(edge)}, the ground ${Integer.toHexString(ground)}", apart <= 8)
    }

    @Test
    fun `tabs show one at a time, and say which is chosen`() {
        show(Block.Tabs(listOf(Tab("Log", listOf(text("It hums."))), Tab("Notes", listOf(text("Twice."))))))
        screen.onNodeWithText("It hums.").assertIsDisplayed()
        screen.onNodeWithText("Twice.").assertDoesNotExist()
        val tab = { name: String -> screen.onNode(hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)) }
        tab("Log").assertIsSelected()
        tab("Notes").assertIsNotSelected().performClick()
        screen.onNodeWithText("Twice.").assertIsDisplayed()
        screen.onNodeWithText("It hums.").assertDoesNotExist()
        tab("Notes").assertIsSelected()
    }

    @Test
    fun `a fold opened in one tab leaves the other tab's closed`() {
        val fold = { name: String -> Block.Collapsible("+ $name", "- $name", listOf(text("Inside $name."))) }
        screen.setContent {
            RedactedTheme {
                androidx.compose.runtime.CompositionLocalProvider(LocalFolds provides androidx.compose.runtime.remember { Folds() }) {
                    Column(Modifier.width(360.dp)) {
                        BlockView(Block.Tabs(listOf(Tab("Log", listOf(fold("A"))), Tab("Notes", listOf(fold("B"))))), actions())
                    }
                }
            }
        }
        screen.onNodeWithText("A").performClick()
        screen.onNodeWithText("Inside A.").assertIsDisplayed()
        screen.onNode(hasText("Notes") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()
        screen.onNodeWithText("B").assertIsDisplayed()
        screen.onNodeWithText("Inside B.").assertDoesNotExist()
    }

    @Test
    fun `tabs shown on their own don't share what is chosen`() {
        val tabs = Block.Tabs(listOf(Tab("Day", listOf(text("Light."))), Tab("Night", listOf(text("Dark.")))))
        screen.setContent {
            RedactedTheme {
                Column(Modifier.width(360.dp)) {
                    BlockView(tabs, actions())
                    BlockView(tabs, actions())
                }
            }
        }
        screen.onAllNodesWithText("Night")[0].performClick()
        screen.onAllNodesWithText("Dark.").assertCountEquals(1)
        screen.onAllNodesWithText("Light.").assertCountEquals(1)
    }
}
