package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.LogLine
import app.redacted.reader.model.Span
import org.junit.Assert.assertEquals
import org.junit.Test

/** The lines beside the text are thin and close to it, so that the words keep their room; only the stripes of a warning are wide. */
class SideLinesTest : ScreenTest() {
    private fun show(vararg blocks: Block) = screen.setContent { RedactedTheme { Column { blocks.forEach { BlockView(it, actions()) } } } }

    private fun startOf(words: String) = screen.onNodeWithText(words, substring = true, useUnmergedTree = true).getBoundsInRoot().left.value

    @Test
    fun `a quote takes little of the line's room, also in a folder and in another quote`() {
        val inner = Block.Quote(listOf(text("in both")))
        show(Block.Quote(listOf(text("quoted"), inner)), Block.Collapsible("+ Log", "- Log", listOf(Block.Quote(listOf(text("in a folder"))))))
        screen.onNodeWithText("Log").performClick()
        assertEquals(12f, startOf("quoted"), 0.5f)
        assertEquals(24f, startOf("in both"), 0.5f)
        assertEquals(16f + 12f, startOf("in a folder"), 0.5f)
    }

    @Test
    fun `a folder with a warning keeps its room for the stripes`() {
        show(Block.Collapsible("< DO NOT ACCESS >", "< CLOSE >", listOf(text("one two"))))
        screen.onNodeWithText("DO NOT ACCESS", substring = true).performClick()
        assertEquals(24f, startOf("one two"), 0.5f)
    }

    @Test
    fun `a speaker's words lie close to the line in their color, and an action where the words do`() {
        show(Block.Log(null, emptyList(), listOf(LogLine.Said("Vale", listOf(Span.Text("Is it on?"))), LogLine.Action(listOf(Span.Text("Silence."))))))
        assertEquals(16f + 12f, startOf("Is it on?"), 0.5f)
        assertEquals(16f + 12f, startOf("Silence."), 0.5f)
    }
}
