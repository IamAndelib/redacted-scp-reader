package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.Credit
import app.redacted.reader.model.CreditRole
import app.redacted.reader.model.PictureCredit
import app.redacted.reader.model.Span
import org.junit.Assert.assertEquals
import org.junit.Test

class EndOfFileTest : ScreenTest() {
    private val done = mutableListOf<String>()
    private val article = Article(
        "scp-0000", "SCP-0000", "https://scpwiki.com/scp-0000",
        credits = listOf(Credit("Ann Vale", CreditRole.AUTHOR)),
        blocks = listOf(Block.Paragraph(listOf(Span.Link("/scp-096", words("the other one"))))),
    )

    private fun show(article: Article) = screen.setContent {
        RedactedTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                EndOfFile(article, { done += it }, { done += it }, { done += "site" }, Modifier)
            }
        }
    }

    private fun tap(text: String) = screen.onNodeWithText(text).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()

    @Test
    fun `names author, license and source, and leads on`() {
        show(article)
        screen.onNodeWithText("Written by Ann Vale").assertIsDisplayed()
        tap("License: CC BY-SA 3.0")
        tap("scpwiki.com/scp-0000")
        screen.onNodeWithText("File closed").performScrollTo().assertIsDisplayed()
        tap("SCP-096")
        tap("Back to Site")
        assertEquals(
            listOf("https://creativecommons.org/licenses/by-sa/3.0/", "https://scpwiki.com/scp-0000", "scp-096", "site"),
            done,
        )
    }

    @Test
    fun `none named, no heading`() {
        show(article.copy(blocks = emptyList()))
        screen.onNodeWithText("Named in this file").assertDoesNotExist()
        screen.onNodeWithText("Picture credits").assertDoesNotExist()
    }

    private fun credits(count: Int) = List(count) { PictureCredit("$it.png", "Maker $it", "CC0", "https://photos.example.org/$it") }

    @Test
    fun `three picture credits stand open, more are folded`() {
        show(article.copy(pictureCredits = credits(4)))
        screen.onNodeWithText("Maker 3", substring = true).assertDoesNotExist()
        tap("Picture credits (4)")
        tap("Picture by Maker 3, CC0, from photos.example.org")
        assertEquals(listOf("https://photos.example.org/3"), done)
    }

    @Test
    fun `few picture credits need no tap`() {
        show(article.copy(pictureCredits = credits(3)))
        screen.onNodeWithText("Picture by Maker 2, CC0, from photos.example.org").performScrollTo().assertIsDisplayed()
    }
}
