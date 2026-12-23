package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import app.redacted.reader.LocalHome
import app.redacted.reader.R
import app.redacted.reader.ScreenTest
import app.redacted.reader.archive.LocalStacks
import app.redacted.reader.archive.madeUpStacks
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.ClassLabel
import app.redacted.reader.model.Credit
import app.redacted.reader.model.CreditRole
import app.redacted.reader.model.FileLink
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.PictureCredit
import app.redacted.reader.model.Span
import org.junit.Assert.assertEquals
import org.junit.Test

class EndOfFileTest : ScreenTest() {
    private val done = mutableListOf<String>()
    private val article = Article(
        "scp-0000",
        "SCP-0000",
        "https://scpwiki.com/scp-0000",
        credits = listOf(Credit("Ann Vale", CreditRole.AUTHOR)),
        blocks = listOf(Block.Paragraph(listOf(Span.Link("/scp-096", words("the other one"))))),
    )

    private fun show(article: Article) = screen.setContent {
        RedactedTheme {
            CompositionLocalProvider(LocalStacks provides madeUpStacks()) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    EndOfFile(article, { done += it }, { done += it }, { done += "site" }, Modifier)
                }
            }
        }
    }

    private fun tap(text: String) = press(screen.onNodeWithText(text))

    /** A button acts a moment after its touch. */
    private fun press(button: SemanticsNodeInteraction) {
        button.performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        screen.waitForIdle()
    }

    @Test
    fun `the credits name the file by its number and by what it is called`() {
        show(article.copy(slug = "scp-096", title = "SCP-096"))
        screen.onNodeWithText("SCP-096 · Lamp").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `names author, license and source, and leads on`() {
        show(article)
        screen.onNodeWithText("Document provenance").assertIsDisplayed()
        screen.onNodeWithText("Author").assertIsDisplayed()
        screen.onNodeWithText("Ann Vale").assertIsDisplayed()
        tap("CC BY-SA 3.0")
        tap("scpwiki.com/scp-0000")
        screen.onNodeWithText("File closed").performScrollTo().assertIsDisplayed()
        screen.onNodeWithText("Cross-references").performScrollTo().assertIsDisplayed()
        screen.onNodeWithText("1 file cited in this document").performScrollTo().assertIsDisplayed()
        tapSaid("SCP-096, Lamp, Keter")
        tapSaid("Back to Site")
        assertEquals(
            listOf("https://creativecommons.org/licenses/by-sa/3.0/", "https://scpwiki.com/scp-0000", "scp-096", "site"),
            done,
        )
    }

    @Test
    fun `a file ends with the plain end mark, whatever its class`() {
        show(article.copy(classes = listOf(ClassLabel(ObjectClass.KETER))))
        screen.onNodeWithTag("end-mark").assertExists()
        screen.onNodeWithText("END OF FILE").assertExists()
    }

    private fun tapSaid(said: String) = press(screen.onNodeWithContentDescription(said))

    @Test
    fun `the files before and after stand on one line with the way to Site`() {
        show(article.copy(previous = FileLink("scp-0099", "SCP-0099"), next = FileLink("lamp-part-two", "Continued in part two")))
        screen.onNodeWithText("0099").assertExists()
        screen.onNodeWithText("Next").assertExists()
        tapSaid("Previous file, SCP-0099")
        tapSaid("Next file, Continued in part two")
        tapSaid("Back to Site")
        assertEquals(listOf("scp-0099", "lamp-part-two", "site"), done)
    }

    @Test
    fun `a numbered file whose page names no others gets its neighbors from the list`() {
        show(article.copy(slug = "scp-004"))
        tapSaid("Previous file, SCP-002")
        tapSaid("Next file, SCP-005")
        assertEquals(listOf("scp-002", "scp-005"), done)
    }

    @Test
    fun `a page without a number that names no others leads only to Site`() {
        show(article.copy(slug = "a-quiet-tale"))
        screen.onNodeWithContentDescription("Back to Site").assertExists()
        screen.onAllNodesWithContentDescription("Next file", substring = true).assertCountEquals(0)
        screen.onAllNodesWithContentDescription("Previous file", substring = true).assertCountEquals(0)
    }

    @Test
    fun `a cited file has its title and class, an unassigned one leads nowhere`() {
        val cited = listOf("/scp-006", "/scp-003").map { Span.Link(it, words("one")) }
        show(article.copy(blocks = listOf(Block.Paragraph(cited))))
        screen.onNodeWithContentDescription("SCP-006, Lamp, Keter").performScrollTo().performClick()
        screen.onNodeWithText("Unassigned", useUnmergedTree = true).assertExists()
        screen.onNodeWithContentDescription("SCP-003, Unassigned").assertHasNoClickAction()
        assertEquals(listOf("scp-006"), done)
    }

    @Test
    fun `none named, no heading`() {
        show(article.copy(blocks = emptyList()))
        screen.onNodeWithText("Cross-references").assertDoesNotExist()
        screen.onNodeWithText("Images").assertDoesNotExist()
    }

    private fun credits(count: Int) = List(count) { PictureCredit("$it.png", "Maker $it", "CC0", "https://photos.example.org/$it") }

    @Test
    fun `three picture credits stand open, more are folded`() {
        show(article.copy(pictureCredits = credits(4)))
        screen.onNodeWithText("Maker 3", substring = true).assertDoesNotExist()
        tap("4 picture credits")
        tap("ATTRIBUTED: Maker 3 · CC0 · photos.example.org")
        assertEquals(listOf("https://photos.example.org/3"), done)
    }

    @Test
    fun `several authors share one label`() {
        show(article.copy(credits = listOf(Credit("Ann Vale", CreditRole.AUTHOR), Credit("Bo Reed", CreditRole.AUTHOR), Credit("Cy Lane", CreditRole.REWRITE))))
        screen.onNodeWithText("Authors").assertIsDisplayed()
        screen.onNodeWithText("Ann Vale, Bo Reed").assertIsDisplayed()
        screen.onNodeWithText("Rewrite").assertIsDisplayed()
        screen.onNodeWithText("Cy Lane").assertIsDisplayed()
    }

    @Test
    fun `several cross-references are counted`() {
        show(article.copy(blocks = listOf(Block.Paragraph(listOf(Span.Link("/scp-096", words("one")), Span.Link("/scp-173", words("two")))))))
        screen.onNodeWithText("2 files cited in this document").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `few picture credits need no tap`() {
        show(article.copy(pictureCredits = credits(3)))
        screen.onNodeWithText("ATTRIBUTED: Maker 2 · CC0 · photos.example.org").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `every value sits on its label's line`() {
        show(article)
        listOf("License" to "CC BY-SA 3.0", "Source" to "scpwiki.com/scp-0000").forEach { (label, value) ->
            val words = screen.onNodeWithText(label, useUnmergedTree = true).performScrollTo().fetchSemanticsNode().boundsInRoot
            val link = screen.onNodeWithText(value, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertEquals("$label: $words, $value: $link", words.center.y, link.center.y, 1.5f)
        }
    }

    @Test
    fun `the way back has the name of the tab it leads to`() {
        screen.setContent {
            RedactedTheme {
                CompositionLocalProvider(LocalHome provides R.string.tab_archive) {
                    EndOfFile(article, {}, {}, { done += "home" }, Modifier)
                }
            }
        }
        screen.onNodeWithText("Site").assertDoesNotExist()
        screen.onNodeWithText("Archive").assertExists()
        screen.onNodeWithContentDescription("Back to Archive").performClick()
        screen.waitForIdle()
        assertEquals(listOf("home"), done)
    }
}
