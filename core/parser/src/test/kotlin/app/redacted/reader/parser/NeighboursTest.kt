package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.FileLink
import app.redacted.reader.model.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The line at the end of a file that leads to the one before and the one after it. Made-up pages and names. */
class NeighboursTest {
    private val story = Block.Paragraph(listOf(Span.Text("The lamp hummed until morning.")))

    private fun blocks(html: String) = WikidotParser().parse(readHtml("""<div id="page-content">$html</div>""").body().child(0))

    private fun read(html: String, title: String = "SCP-0000") = neighbours(blocks(html), title)

    @Test
    fun `the line at the end becomes the file before and the file after`() {
        val found =
            read(
                """<p>The lamp hummed until morning.</p>
            <div style="text-align: center;"><p>« <a href="/scp-0099">SCP-0099</a> | SCP-0000 | <a href="/scp-0101">SCP-0101</a> »</p></div>""",
            )
        assertEquals(FileLink("scp-0099", "SCP-0099"), found.previous)
        assertEquals(FileLink("scp-0101", "SCP-0101"), found.next)
        assertEquals(listOf(story), found.blocks)
    }

    @Test
    fun `a hub in the middle stays as a line of its own`() {
        val found = read(
            """<p>The lamp hummed until morning.</p>
               <p>&lt;&lt; <a href="/first-light">First Light</a> | <a href="/lamp-hub">Lamp Hub</a> | <a href="/last-light">Last Light</a> &gt;&gt;</p>""",
            title = "Middle Light",
        )
        assertEquals(FileLink("first-light", "First Light"), found.previous)
        assertEquals(FileLink("last-light", "Last Light"), found.next)
        assertEquals(listOf(story, Block.Paragraph(listOf(Span.Link("/lamp-hub", listOf(Span.Text("Lamp Hub")))))), found.blocks)
    }

    @Test
    fun `a line that only goes on leads to the next file`() {
        val found = read("""<p>The lamp hummed until morning.</p><p><a href="/lamp-part-two">Continued in part two</a> &gt;&gt;</p>""")
        assertNull(found.previous)
        assertEquals(FileLink("lamp-part-two", "Continued in part two"), found.next)
        assertEquals(listOf(story), found.blocks)
    }

    @Test
    fun `footnotes after the line don't hide it, and the same line at the top stays to lead on before reading`() {
        val line = """<p>« <a href="/scp-0099">SCP-0099</a> | SCP-0000 | <a href="/scp-0101">SCP-0101</a> »</p>"""
        val found =
            read(
                """$line<p>The lamp hummed until morning.<sup class="footnoteref"><a id="footnoteref-1" href="javascript:;">1</a></sup></p>$line
            <div class="footnotes-footer"><div class="title">Footnotes</div><div class="footnote-footer" id="footnote-1"><a href="javascript:;">1</a>. A lamp.</div></div>""",
            )
        assertEquals(FileLink("scp-0101", "SCP-0101"), found.next)
        assertEquals(3, found.blocks.size)
        assertEquals(true, found.blocks.first() is Block.Paragraph && found.blocks.last() is Block.Footnotes)
    }

    @Test
    fun `double bars are bars, and the page's own title between them goes`() {
        val found = read(
            """<p>The lamp hummed until morning.</p>
               <p style="text-align: center;"><strong>|| Lamp #2: The Long Night || <a href="/lamp-three">Lamp #3</a> »</strong></p>""",
            title = "Lamp #2: The Long Night",
        )
        assertNull(found.previous)
        assertEquals(FileLink("lamp-three", "Lamp #3"), found.next)
        assertEquals(listOf(story), found.blocks)
        val hub =
            read(
                """<p>The lamp hummed until morning.</p><p>« <a href="/lamp-one">One</a> || <a href="/lamp-hub">HUB</a> || <a href="/lamp-three">Three</a> »</p>""",
            )
        assertEquals(Block.Paragraph(listOf(Span.Link("/lamp-hub", listOf(Span.Text("HUB"))))), hub.blocks.last())
    }

    @Test
    fun `lines that are not such a line stay where they are`() = listOf(
        // No arrows: a list of links.
        """<p><a href="/scp-0099">SCP-0099</a> | <a href="/scp-0101">SCP-0101</a></p>""",
        // More of the story after it.
        """<p>« <a href="/scp-0099">SCP-0099</a> | <a href="/scp-0101">SCP-0101</a> »</p><p>And then the lamp went out.</p>""",
        // A page outside the wiki.
        """<p>« <a href="https://example.org/lamps">Lamps</a> | <a href="/scp-0101">SCP-0101</a> »</p>""",
        // Other words beside a link.
        """<p>« back to <a href="/scp-0099">the start</a> | <a href="/scp-0101">SCP-0101</a> »</p>""",
        // One link between both arrows: a hub, not a way on.
        """<p>« <a href="/lamp-hub">THE LAMP HUB</a> »</p>""",
    ).forEach { html ->
        val all = blocks("<p>The lamp hummed until morning.</p>$html")
        val found = neighbours(all, "SCP-0000")
        assertNull(html, found.previous)
        assertNull(html, found.next)
        assertEquals(html, all, found.blocks)
    }
}
