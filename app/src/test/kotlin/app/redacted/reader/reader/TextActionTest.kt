package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import org.junit.Assert.assertEquals
import org.junit.Test

/** Every action written as words looks and answers the same: one underlined style, a rounded tint when pressed. */
class TextActionTest : ScreenTest() {
    private fun actionsOnScreen() = screen.onAllNodesWithTag(TEXT_ACTION, useUnmergedTree = true).fetchSemanticsNodes()
        .map { node -> node.config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString(" ") }.sorted()

    @Test
    fun `the withheld card, the place bar and the end of a file all use the one text action`() {
        val taps = mutableListOf<String>()
        val article = Article("scp-0000", "SCP-0000", "https://scpwiki.com/scp-0000")
        screen.setContent {
            RedactedTheme {
                Column(androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    BlockView(Block.Unsupported("<div/>"), actions().copy(onOpenOriginal = { taps += "original" }))
                    PlaceBar("Description", 3) { taps += "outline" }
                    EndOfFile(article, { taps += "web" }, {}, {}, androidx.compose.ui.Modifier)
                }
            }
        }
        assertEquals(listOf("Access original", "CC BY-SA 3.0", "Outline", "scpwiki.com/scp-0000"), actionsOnScreen())
        listOf("Access original", "Outline").forEach { screen.onNodeWithText(it).performScrollTo().assertHeightIsAtLeast(48.dp).performClick() }
        assertEquals(listOf("original", "outline"), taps)
    }
}
