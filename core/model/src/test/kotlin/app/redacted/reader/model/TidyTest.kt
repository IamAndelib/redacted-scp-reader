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
            // In the fold, the rule right under its heading goes too.
            listOf(Block.Collapsible("+", "-", listOf(p("A"))), Block.Quote(tidy), Block.Tabs(listOf(Tab("Log", tidy)))),
            listOf(Block.Collapsible("+", "-", messy), Block.Quote(messy), Block.Tabs(listOf(Tab("Log", messy)))).tidied(),
        )
    }

    @Test
    fun `nothing else changes`() {
        val page = listOf(name, p("A"), rule, Block.Code("x"), rule, Block.Collapsible("+", "-", listOf(p("B"))))
        assertEquals(page, page.tidied())
    }

    @Test
    fun `inside footnotes, clippings, list items and table cells too`() {
        val messy = listOf(p("A"), rule, rule, p(""), p("B"))
        val tidy = listOf(p("A"), rule, p("B"))
        assertEquals(
            listOf(
                Block.Footnotes(listOf(Footnote(1, listOf(Span.Text("Note")), tidy))),
                Block.Clipping(listOf(Span.Text("The Daily")), body = tidy),
                Block.ListBlock(false, listOf(tidy)),
                Block.Table(listOf(listOf(TableCell(tidy)))),
            ),
            listOf(
                Block.Footnotes(listOf(Footnote(1, listOf(Span.Text("Note")), messy))),
                Block.Clipping(listOf(Span.Text("The Daily")), body = messy),
                Block.ListBlock(false, listOf(messy)),
                Block.Table(listOf(listOf(TableCell(messy)))),
            ).tidied(),
        )
    }

    @Test
    fun `a rule right under a fold's heading goes`() = assertEquals(
        listOf(Block.Collapsible("+", "-", listOf(p("A")))),
        listOf(Block.Collapsible("+", "-", listOf(rule, p(" "), p("A")))).tidied(),
    )

    @Test
    fun `a rule at the very end of the page goes, END OF FILE draws its own`() {
        assertEquals(listOf(p("A")), listOf(p("A"), rule, p("")).tidied())
        // Only at the page's end: a fold that ends on a rule keeps it.
        assertEquals(
            listOf(Block.Collapsible("+", "-", listOf(p("A"), rule)), p("B")),
            listOf(Block.Collapsible("+", "-", listOf(p("A"), rule)), p("B")).tidied(),
        )
    }
}
