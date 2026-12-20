package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Test

class FactLineTest {
    private fun line(bold: String, rest: String = " x") = Block.Paragraph(listOf(Span.Bold(listOf(Span.Text(bold))), Span.Text(rest)))

    @Test
    fun `number and class are facts from the archive`() = mapOf(
        line("Item #:", " SCP-0000") to true,
        line("Object Class:", " Euclid") to true,
        line("Item Number:", " SCP-0000") to true,
        line("Description:") to false,
        line("Item #:", "It hums. ".repeat(40)) to false,
        line("Itemized list:") to false,
        Block.Paragraph(listOf(Span.Text("Object Class: Euclid"))) to false,
    ).forEach { (paragraph, fact) -> assertEquals("$paragraph".take(80), fact, paragraph.isFact()) }
}
