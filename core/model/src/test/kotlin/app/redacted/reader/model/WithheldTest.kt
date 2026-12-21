package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Test

class WithheldTest {
    @Test
    fun `the file's withheld parts, in reading order, wherever they are`() {
        val blocks = listOf(
            Block.Unsupported("<div/>", "First"),
            Block.Collapsible("+", "-", listOf(Block.Unsupported("<div/>", "Folded"))),
            Block.Unsupported("<div/>", null),
            Block.Tabs(listOf(Tab("Log", listOf(Block.Unsupported("<div/>", "In a tab"))))),
            Block.Footnotes(listOf(Footnote(1, emptyList(), listOf(Block.Unsupported("<div/>", "In a note"))))),
        )
        assertEquals(listOf("First", "Folded", "In a tab", "In a note"), withheldParts(blocks))
    }
}
