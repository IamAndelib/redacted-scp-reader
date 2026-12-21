package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Test

class WithheldRunTest {
    private val text = Block.Paragraph(listOf(Span.Text("It hums.")))
    private fun odd(hint: String) = Block.Unsupported("<div></div>", hint)

    @Test
    fun `a run of parts the reader can't draw is counted at its start, and hidden after`() {
        val blocks = listOf(text, odd("a"), odd("b"), odd("c"), text, odd("d"))
        assertEquals(listOf(null, 3, 0, 0, null, 1), blocks.indices.map { blocks.withheldAt(it) })
    }
}
