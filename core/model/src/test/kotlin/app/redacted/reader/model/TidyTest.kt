package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TidyTest {
    private fun p(text: String) = Block.Paragraph(listOf(Span.Text(text)))
    private val rule = Block.Divider
    private val name = Block.Heading(2, listOf(Span.Text("Notes")))

    @Test
    fun `two rules in a row are one`() = assertEquals(listOf(p("A"), rule, p("B")), listOf(p("A"), rule, rule, p("B")).tidied())

    @Test
    fun `a rule right under a heading goes`() = assertEquals(listOf(name, p("A")), listOf(name, rule, p("A")).tidied())

    @Test
    fun `empty paragraphs go, a footnote's number is not empty`() {
        val breaks = Block.Paragraph(listOf(Span.LineBreak, Span.Text("  "), Span.Bold(listOf(Span.Text("")))))
        val note = Block.Paragraph(listOf(Span.FootnoteRef(1)))
        assertEquals(listOf(p("A"), note), listOf(p("A"), Block.Paragraph(emptyList()), breaks, note).tidied())
    }

    @Test
    fun `a rule, an empty line and a rule are one rule`() = assertEquals(listOf(p("A"), rule, p("B")), listOf(p("A"), rule, p(" "), rule, p("B")).tidied())

    @Test
    fun `inside folds, quotes and tabs too`() {
        val messy = listOf(rule, rule, p(""), p("A"))
        val tidy = listOf(rule, p("A"))
        assertEquals(
            listOf(Block.Collapsible("+", "-", tidy), Block.Quote(tidy), Block.Tabs(listOf(Tab("Log", tidy)))),
            listOf(Block.Collapsible("+", "-", messy), Block.Quote(messy), Block.Tabs(listOf(Tab("Log", messy)))).tidied(),
        )
    }

    @Test
    fun `nothing else changes`() {
        val page = listOf(name, p("A"), rule, Block.Code("x"), rule, Block.Collapsible("+", "-", listOf(p("B"))))
        assertEquals(page, page.tidied())
    }
}
