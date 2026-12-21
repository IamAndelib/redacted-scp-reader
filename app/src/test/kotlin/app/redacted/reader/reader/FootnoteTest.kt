package app.redacted.reader.reader

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.Footnote
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Span
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Test

/** The HTML's structure is copied, the words are made up. */
class FootnoteTest : ScreenTest() {
    private fun open(vararg blocks: Block) = screen.setContent {
        RedactedTheme {
            val article = Article("scp-0000", "SCP-0000", "https://scpwiki.com/scp-0000", blocks = blocks.toList())
            ReadingPage("SCP-0000", ReaderState.Shown(article), ReaderSettings(), {}, {}, {}, {}, {}, {})
        }
    }

    private val hums = Block.Paragraph(listOf(Span.Text("At night, the lamp hums"), Span.FootnoteRef(1), Span.Text(".")))
    private val notes = Block.Footnotes(listOf(Footnote(1, words("Only when nobody listens."))))

    @Test
    fun `the number opens its note, and the cross closes it`() {
        open(hums, notes)
        screen.onNodeWithText("At night", substring = true).performFirstLinkClick()
        screen.onNodeWithText("FOOTNOTE 1").assertIsDisplayed()
        screen.onNodeWithText("“the lamp hums”").assertIsDisplayed()
        // In the card; the list at the end is folded.
        screen.onAllNodesWithText("Only when nobody listens.").assertCountEquals(1)
        screen.onNodeWithContentDescription("Close").performClick()
        screen.waitForIdle()
        screen.onNodeWithText("FOOTNOTE 1").assertDoesNotExist()
    }

    @Test
    fun `the cross sits on the line of the card's heading, also over a short note`() {
        screen.setContent { RedactedTheme { FootnoteContent(1, "hums", Footnote(1, words("Yes.")), actions()) {} } }
        val label = screen.onNodeWithText("FOOTNOTE 1").getBoundsInRoot()
        val cross = screen.onNodeWithContentDescription("Close").getBoundsInRoot()
        val middle = { top: Dp, bottom: Dp -> (top + bottom) / 2 }
        assertEquals(middle(label.top, label.bottom).value, middle(cross.top, cross.bottom).value, 1f)
        assertTrue("the cross is at least 48 dp", cross.height >= 48.dp && cross.width >= 48.dp)
    }

    @Test
    fun `a tap beside a footnote's small number, within a finger's width, opens it`() {
        open(hums, notes)
        val node = screen.onNodeWithText("At night", substring = true)
        val layouts = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
        val layout = layouts.first()
        val number = layout.getBoundingBox(layout.layoutInput.text.text.indexOf("hums") + 4)
        val density = node.fetchSemanticsNode().layoutInfo.density.density
        // 16 dp to the right of the number and 10 dp below it: outside the glyph, inside a finger's reach.
        node.performTouchInput { click(Offset(number.right + 16 * density, number.center.y + 10 * density)) }
        screen.onNodeWithText("FOOTNOTE 1").assertIsDisplayed()
    }

    @Test
    fun `a tap far from the number opens nothing`() {
        open(hums, notes)
        val node = screen.onNodeWithText("At night", substring = true)
        node.performTouchInput { click(Offset(2f, centerY)) }
        screen.onNodeWithText("FOOTNOTE 1").assertDoesNotExist()
    }

    @Test
    fun `the notes are also listed where the page has them, in a fold that is closed at first`() {
        val picture = Block.Image("https://scp-wiki.wdfiles.com/a.jpg")
        open(hums, Block.Footnotes(listOf(Footnote(1, words("Only when nobody listens.")), Footnote(2, words("Seen:"), listOf(picture)))))
        screen.onNodeWithText("2 NOTES · 1 IMAGE").assertIsDisplayed()
        screen.onNodeWithText("Only when nobody listens.").assertDoesNotExist()
        screen.onNodeWithText("Footnotes").performClick()
        screen.onNodeWithText("Only when nobody listens.").assertIsDisplayed()
    }

    @Test
    fun `a note holding a list shows it, in the card and at the end`() {
        val list = Block.ListBlock(false, listOf(listOf(text("Ann")), listOf(text("Ben"))))
        open(hums, Block.Footnotes(listOf(Footnote(1, words("Seen by:"), listOf(list)))))
        screen.onNodeWithText("Footnotes").performClick()
        screen.onNodeWithText("At night", substring = true).performFirstLinkClick()
        screen.onAllNodesWithText("Ben").assertCountEquals(2)
    }

    @Test
    fun `a number without its note says so`() {
        open(Block.Paragraph(listOf(Span.Text("It hums"), Span.FootnoteRef(3))))
        screen.onNodeWithText("It hums", substring = true).performFirstLinkClick()
        screen.onNodeWithText("FOOTNOTE 3").assertIsDisplayed()
        screen.onNodeWithText("This note isn’t on the page.").assertIsDisplayed()
    }

    @Test
    fun `a screen reader says that it is a footnote`() {
        open(hums, notes)
        screen.onNodeWithText("the lamp hums (footnote 1).", substring = true).assertExists()
    }
}
