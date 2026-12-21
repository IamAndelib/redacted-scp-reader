package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.NewsprintPaper
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** A clipping set Plain is a card in the reading style: nothing of the newspaper's look, every word still there. */
class PlainClippingTest : ScreenTest() {
    private val pictures by lazy { MadeUpPictures(ApplicationProvider.getApplicationContext()) }
    private val clipping = Block.Clipping(
        masthead = words("The Evening Lamp"),
        subtitle = words("Since the first light"),
        dateline = listOf(words("Portland"), words("Third of May")),
        headlines = listOf(words("Lamp hums all night")),
        body = listOf(text("Seen again."), picture("wide.jpg", caption = "The lamp on the stair")),
    )

    private fun plain() = screen.setContent {
        RedactedTheme {
            WithPictures(pictures) { Column(Modifier.width(360.dp)) { ClippingView(clipping, actions(), plainAtFirst = true) } }
        }
    }

    @Test
    fun `paper, place and date are one typewriter line, the headline follows`() {
        plain()
        screen.onNodeWithText("The Evening Lamp · Since the first light · Portland · Third of May").assertExists()
        screen.onNodeWithText("Lamp hums all night").assertExists()
        screen.onNodeWithText("Seen again.").assertExists()
    }

    @Test
    fun `a plain clipping has none of the paper's colors`() {
        plain()
        val card = screen.onNodeWithTag("clipping").captureToImage().asAndroidBitmap()
        assertNotEquals(NewsprintPaper.toArgb(), card.getPixel(card.width / 2, card.height - 4))
    }

    @Test
    fun `a picture is one line with its description, and shows in its place when tapped`() {
        plain()
        screen.onNodeWithText("Picture: The lamp on the stair").assertExists()
        assertEquals(0, screen.onAllNodesWithContentDescription("Picture").fetchSemanticsNodes().size)
        screen.onNodeWithText("Picture: The lamp on the stair").performClick()
        screen.waitUntil(5000) { screen.onAllNodesWithContentDescription("Picture").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `on newsprint the picture shows as it is`() {
        screen.setContent {
            RedactedTheme { WithPictures(pictures) { Column(Modifier.width(360.dp)) { ClippingView(clipping, actions()) } } }
        }
        screen.waitUntil(5000) { screen.onAllNodesWithContentDescription("Picture").fetchSemanticsNodes().isNotEmpty() }
        screen.onNodeWithText("Picture: The lamp on the stair").assertDoesNotExist()
    }
}
