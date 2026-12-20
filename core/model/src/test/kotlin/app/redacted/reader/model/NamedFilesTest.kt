package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Test

class NamedFilesTest {
    private fun link(href: String) = Span.Link(href, listOf(Span.Text("a file")))

    private fun article(vararg blocks: Block) =
        Article("scp-173", "SCP-173", "https://scpwiki.com/scp-173", blocks = blocks.toList())

    @Test
    fun `names linked files once and without previous and next`() {
        val article = article(
            Block.Paragraph(listOf(Span.Text("See "), link("/scp-096"), Span.Bold(listOf(link("https://scpwiki.com/scp-049"))))),
            Block.Collapsible("+", "-", listOf(Block.Quote(listOf(Block.Paragraph(listOf(link("/scp-096"), link("/scp-3000-j"))))))),
            Block.Paragraph(listOf(link("/scp-173"), link("/licensing-guide"), link("https://example.org/scp-001"), link("#top"))),
            Block.Paragraph(listOf(Span.Text("« "), link("/scp-172"), Span.Text(" | SCP-173 | "), link("/scp-174"), Span.Text(" »"))),
            Block.Paragraph(listOf(Span.Text("<< "), link("/scp-171"), Span.Text(" | SCP-173 >>"))),
        )
        assertEquals(listOf("scp-096", "scp-049", "scp-3000-j"), namedFiles(article))
    }

    @Test
    fun `finds links in footnotes, tables and headings, five at most`() {
        val article = article(
            Block.Heading(2, listOf(link("/scp-1000"))),
            Block.Table(listOf(listOf(TableCell(listOf(Block.Paragraph(listOf(link("/scp-1001")))))))),
            Block.Image("a.png", listOf(link("/scp-1002"))),
            Block.Footnotes(listOf(Footnote(1, listOf(link("/scp-1003"))))),
            Block.Paragraph((1004..1009).map { link("/scp-$it") }),
        )
        assertEquals((1000..1004).map { "scp-$it" }, namedFiles(article))
    }
}
