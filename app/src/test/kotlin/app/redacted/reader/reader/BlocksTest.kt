package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.PictureCredit
import app.redacted.reader.model.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlocksTest : ScreenTest() {
    private val pictures by lazy { MadeUpPictures(ApplicationProvider.getApplicationContext()) }

    private fun show(vararg blocks: Block, actions: BlockActions = actions()) = screen.setContent {
        RedactedTheme { WithPictures(pictures) { Column { blocks.forEach { BlockView(it, actions) } } } }
    }

    @Test
    fun `a section's name is a heading above its text, and shown once`() {
        show(bold("Description:"), Block.Heading(1, words("Test log")))
        screen.onAllNodesWithText("Description", substring = true).assertCountEquals(1)
        screen.onAllNodes(isHeading()).assertCountEquals(2)
        screen.onNodeWithText("Description").assertIsDisplayed()
        screen.onNodeWithText("It hums.").assertIsDisplayed()
    }

    @Test
    fun `inside a quote nothing is taken apart`() {
        show(Block.Quote(listOf(bold("Note:"))))
        screen.onNodeWithText("Note: It hums.").assertIsDisplayed()
        screen.onAllNodes(isHeading()).assertCountEquals(0)
    }

    @Test
    fun `redactions are read out as a word`() {
        show(text("Dr. ████ left."))
        screen.onNodeWithText("Dr. redacted left.").assertIsDisplayed()
    }

    @Test
    fun `a picture has its own proportions, its caption and who made it`() {
        val credit = PictureCredit("wide.jpg", "Ann Vale", "CC BY 2.0", "https://photos.example.org/1")
        show(picture("wide.jpg", credit = credit), picture("tall.jpg"))
        screen.onNodeWithText("Caption of wide.jpg").assertIsDisplayed()
        screen.onNodeWithText("Picture by Ann Vale, CC BY 2.0, from photos.example.org").assertIsDisplayed()
        screen.onNodeWithText("The page doesn’t name who made this picture").assertExists()
        val (wide, tall) = screen.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Picture")))
            .fetchSemanticsNodes().map { it.size }
        assertEquals(2f, wide.width.toFloat() / wide.height, 0.05f)
        assertEquals(0.5f, tall.width.toFloat() / tall.height, 0.05f)
    }

    @Test
    fun `a picture that can't be shown says so and keeps its caption`() {
        show(picture("broken.jpg"), Block.Image("file:///etc/hosts", words("Strange address")))
        screen.onAllNodesWithText("This picture can’t be shown.").assertCountEquals(2)
        screen.onNodeWithText("Caption of broken.jpg").assertIsDisplayed()
        screen.onNodeWithText("Strange address").assertIsDisplayed()
        screen.onNodeWithText("Try again").performClick()
        screen.waitForIdle()
        assertEquals(2, pictures.asked.size)
    }

    @Test
    fun `a picture elsewhere isn't asked for before the reader says so`() {
        var always = 0
        show(picture("wide.jpg", server = "pictures.example.org"), actions = actions { always++ })
        screen.onNodeWithText("Picture from pictures.example.org").assertIsDisplayed()
        assertEquals(emptyList<String>(), pictures.asked)
        screen.onNodeWithText("Always show these").performClick()
        assertEquals(1, always)
        screen.onNodeWithText("Show picture").performClick()
        screen.onNodeWithContentDescription("Picture").assertIsDisplayed()
        assertEquals(listOf("https://pictures.example.org/wide.jpg"), pictures.asked)
    }

    @Test
    fun `with always, it loads by itself`() {
        show(picture("wide.jpg", server = "pictures.example.org"), actions = actions(always = true))
        screen.onNodeWithContentDescription("Picture").assertIsDisplayed()
    }

    @Test
    fun `a picture opens alone, with its source, and closes`() {
        val links = mutableListOf<LinkTarget>()
        val credit = PictureCredit("wide.jpg", "Ann Vale", sourceUrl = "https://photos.example.org/1")
        show(picture("wide.jpg", credit = credit), actions = actions(links::add))
        screen.onNodeWithContentDescription("Picture").performClick()
        screen.onNodeWithText("photos.example.org", useUnmergedTree = true).performClick()
        assertEquals(listOf<LinkTarget>(LinkTarget.Web("https://photos.example.org/1")), links)
        screen.onNodeWithContentDescription("Close").performClick()
        screen.onNodeWithContentDescription("Close").assertDoesNotExist()
    }

    @Test
    fun `the text being read stays when a picture above it arrives`() {
        val blocks = listOf(text("First."), picture("slow.jpg")) + List(40) { text("Paragraph $it.") }
        lateinit var list: LazyListState
        screen.setContent {
            list = rememberLazyListState()
            RedactedTheme {
                WithPictures(pictures) {
                    LazyColumn(state = list) { itemsIndexed(blocks) { index, block -> BlockView(block, actions().holding(list, index)) } }
                }
            }
        }
        screen.onNodeWithText("Caption of slow.jpg").assertIsDisplayed()
        screen.runOnIdle { list.dispatchRawDelta(250f) }
        val before = screen.onNodeWithText("Paragraph 1.").getBoundsInRoot().top
        val height = screen.runOnIdle { list.layoutInfo.visibleItemsInfo.first { it.index == 1 }.size }
        pictures.arrive.complete(Unit)
        fun now() = screen.runOnIdle { list.layoutInfo.visibleItemsInfo.first { it.index == 1 }.size }
        repeat(100) { if (now() == height) Thread.sleep(20) }
        assertTrue("the picture never came", now() > height)
        assertEquals(before.value, screen.onNodeWithText("Paragraph 1.").getBoundsInRoot().top.value, 1f)
    }
}
