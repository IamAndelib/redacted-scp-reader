package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pictures that do something at a touch: covered ones, two over each other, and a row. */
class PictureSetsTest : ScreenTest() {
    private val pictures by lazy { MadeUpPictures(screen.activity) }

    private fun page(vararg blocks: Block, others: Boolean = false) = screen.setContent {
        RedactedTheme {
            WithPictures(pictures) {
                Column(Modifier.verticalScroll(rememberScrollState())) { BlockColumn(blocks.toList(), actions(always = others)) }
            }
        }
    }

    private fun loaded(count: Int = 1) = screen.waitUntil(5000) { screen.onAllNodesWithContentDescription("Picture").fetchSemanticsNodes().size >= count }

    @Test
    fun `an obscured picture is revealed at a touch, in its place, and only then opens larger`() {
        page(picture("wide.jpg").copy(obscured = true))
        screen.onNodeWithText("OBSCURED").assertIsDisplayed()
        screen.onAllNodesWithContentDescription("Picture").fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
        screen.onNodeWithText("Reveal").performClick()
        screen.onNodeWithText("OBSCURED").assertDoesNotExist()
        loaded()
        screen.onNodeWithContentDescription("Picture").performClick()
        screen.onNodeWithTag("exhibits").assertIsDisplayed()
    }

    @Test
    fun `a revealed picture can be covered again, one the page doesn't cover can't`() {
        page(picture("wide.jpg").copy(obscured = true), picture("huge.jpg"))
        screen.onNodeWithText("Reveal").performClick()
        loaded(2)
        screen.onNodeWithContentDescription("Obscure").performClick()
        screen.onNodeWithText("OBSCURED").assertIsDisplayed()
        screen.onNodeWithTag("exhibits").assertDoesNotExist()
        screen.onNodeWithContentDescription("Obscure").assertDoesNotExist()
    }

    @Test
    fun `the mark that covers a picture again is at its top right, away from the one that says it opens`() {
        page(picture("huge.jpg").copy(obscured = true))
        screen.onNodeWithText("Reveal").performClick()
        loaded()
        val shown = screen.onNodeWithContentDescription("Picture").getUnclippedBoundsInRoot()
        val touch = screen.onNodeWithContentDescription("Obscure").getUnclippedBoundsInRoot()
        val opens = screen.onNodeWithTag("expand", useUnmergedTree = true).getUnclippedBoundsInRoot()
        // The mark stands in the middle of what can be touched, straight above the other one, as far from the edges.
        assertEquals(10f + 22f / 2, (shown.right - (touch.left + touch.right) / 2).value, 1f)
        assertEquals(10f + 22f / 2, ((touch.top + touch.bottom) / 2 - shown.top).value, 1f)
        assertEquals(((opens.left + opens.right) / 2).value, ((touch.left + touch.right) / 2).value, 1f)
    }

    @Test
    fun `a swipe through the file's pictures doesn't come upon an obscured one`() {
        val clear = picture("wide.jpg")
        val hidden = picture("tall.jpg").copy(obscured = true)
        assertEquals(listOf(clear), viewable(Exhibits("SCP-0000", listOf(clear, hidden)), clear, showOthers = false).pictures)
        assertEquals(listOf(clear, hidden), viewable(Exhibits("SCP-0000", listOf(clear, hidden)), hidden, showOthers = false).pictures)
    }

    private fun shared() = screen.onNodeWithTag("compare").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current

    @Test
    fun `a drag anywhere on two pictures moves the line between them, and stops at their edges`() {
        page(Block.Compare(picture("wide.jpg"), picture("huge.jpg"), words("Before and after.")))
        assertEquals(0.5f, shared(), 0.01f)
        screen.onNodeWithTag("compare").performTouchInput { swipe(percentOffset(0.2f, 0.2f), percentOffset(0.45f, 0.2f), 400) }
        assertTrue("${shared()}", shared() in 0.6f..0.76f)
        screen.onNodeWithTag("compare").performTouchInput { swipe(percentOffset(0.95f, 0.8f), percentOffset(0.01f, 0.8f), 400) }
        assertEquals(0f, shared(), 0.1f)
        screen.onNodeWithText("Before and after.").assertIsDisplayed()
    }

    @Test
    fun `a row shows one picture at a time, by swipe or arrow, and says which`() {
        page(Block.PictureRow(listOf(picture("wide.jpg"), picture("huge.jpg"), picture("tall.jpg")), words("Three lamps.")))
        screen.onNodeWithText("1 OF 3").assertIsDisplayed()
        screen.onNodeWithContentDescription("Previous picture").assertIsNotEnabled()
        screen.onNodeWithContentDescription("Next picture").performClick()
        screen.onNodeWithText("2 OF 3").assertIsDisplayed()
        screen.onNodeWithTag("row").performTouchInput { swipeLeft() }
        screen.onNodeWithText("3 OF 3").assertIsDisplayed()
        screen.onNodeWithContentDescription("Next picture").assertIsNotEnabled()
        screen.onNodeWithText("Three lamps.").assertIsDisplayed()
    }

    @Test
    fun `sets with a picture from elsewhere ask first, once for all of them`() {
        val far = picture("wide.jpg", server = "pictures.example.org")
        page(Block.PictureRow(listOf(picture("huge.jpg"), far, far)))
        screen.onNodeWithText("EXTERNAL EXHIBIT · PICTURES.EXAMPLE.ORG").assertIsDisplayed()
        assertTrue(pictures.asked.isEmpty())
        screen.onNodeWithText("Show picture").performClick()
        screen.onNodeWithText("1 OF 3").assertIsDisplayed()
        assertEquals(0, screen.onAllNodesWithTag("compare").fetchSemanticsNodes().size)
    }

    @Test
    fun `every server that pictures of a set come from is named`() {
        page(Block.Compare(picture("wide.jpg", server = "one.example.org"), picture("huge.jpg", server = "two.example.org")))
        screen.onNodeWithText("EXTERNAL EXHIBIT · ONE.EXAMPLE.ORG, TWO.EXAMPLE.ORG").assertIsDisplayed()
    }

    @Test
    fun `an enlarged picture of a row stays open when the screen is made again`() {
        val again = StateRestorationTester(screen)
        again.setContent {
            RedactedTheme { WithPictures(pictures) { BlockColumn(listOf(Block.PictureRow(listOf(picture("wide.jpg"), picture("huge.jpg")))), actions()) } }
        }
        loaded()
        screen.onAllNodesWithContentDescription("Picture")[0].performClick()
        screen.onNodeWithTag("exhibits").assertIsDisplayed()
        again.emulateSavedInstanceStateRestore()
        screen.onNodeWithTag("exhibits").assertIsDisplayed()
    }

    @Test
    fun `a screen reader meets the first of two pictures first`() {
        page(Block.Compare(picture("wide.jpg").copy(altText = "Before"), picture("huge.jpg").copy(altText = "After")))
        loaded(0)
        val order = listOf("Before", "After").map { name ->
            generateSequence(screen.onNodeWithContentDescription(name).fetchSemanticsNode()) { it.parent }.take(2).sumOf { it.config.getOrElse(SemanticsProperties.TraversalIndex) { 0f }.toDouble() }
        }
        assertTrue("$order", order[0] < order[1])
    }
}
