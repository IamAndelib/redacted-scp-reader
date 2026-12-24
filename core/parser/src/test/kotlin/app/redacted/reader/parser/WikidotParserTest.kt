package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Footnote
import app.redacted.reader.model.Span
import app.redacted.reader.model.plainText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The HTML copies Wikidot's structure; the words are made up, so no wiki text is stored here. */
class WikidotParserTest {
    @Test
    fun `the page's own table of contents is one line, and other boxes of that name stay`() {
        val list = """<div id="toc"><div id="toc-action-bar"><a href="javascript:;">Fold</a><a style="display: none" href="javascript:;">Unfold</a></div>
            <div class="title">Table of Contents</div><div id="toc-list"><div><a href="#toc0">The lamp</a></div></div></div>"""
        val page = { box: String -> """<div id="page-content">$box<h2 id="toc0"><span>The lamp</span></h2></div>""" }
        assertEquals(listOf(Block.Contents, Block.Heading(2, listOf(Span.Text("The lamp")))), WikidotParser().parse(page(list)))
        // The wiki often centers it in a table of one cell.
        assertEquals(Block.Contents, WikidotParser().parse(page("<table><tr><td>$list</td></tr></table>")).first())
        assertTrue(WikidotParser().parse(page("""<div id="toc"><p>Made by hand.</p></div>""")).plainText().contains("Made by hand."))
        val changed = list.replace("</div></div></div>", "</div></div><p>Do not count them.</p></div>")
        assertTrue(WikidotParser().parse(page(changed)).plainText().contains("Do not count them."))
    }

    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")

    private fun text(value: String) = Span.Text(value)

    @Test
    fun `reads a labelled paragraph`() {
        assertEquals(
            listOf(Block.Paragraph(listOf(Span.Bold(listOf(text("Item #:"))), text(" SCP-0000")))),
            parse("<p><strong>Item #:</strong> SCP-0000</p>"),
        )
    }

    @Test
    fun `reads a collapsible with what is inside it`() {
        val html = """
            <div class="collapsible-block">
              <div class="collapsible-block-folded"><a class="collapsible-block-link">+ Open log</a></div>
              <div class="collapsible-block-unfolded" style="display:none">
                <div class="collapsible-block-unfolded-link"><a class="collapsible-block-link">- Close log</a></div>
                <div class="collapsible-block-content"><p>One.</p><blockquote><p>Two.</p></blockquote></div>
              </div>
            </div>"""
        assertEquals(
            listOf(
                Block.Collapsible(
                    "+ Open log",
                    "- Close log",
                    listOf(
                        Block.Paragraph(listOf(text("One."))),
                        Block.Quote(listOf(Block.Paragraph(listOf(text("Two."))))),
                    ),
                ),
            ),
            parse(html),
        )
    }

    @Test
    fun `reads a picture and its caption`() {
        val html = """<div class="scp-image-block block-right"><img src="https://example.org/a.jpg">
            <div class="scp-image-caption"><p>A lamp.</p></div></div>"""
        assertEquals(listOf(Block.Image("https://example.org/a.jpg", listOf(text("A lamp.")))), parse(html))
    }

    @Test
    fun `keeps footnote numbers and links`() {
        val html = """<p>It hums<sup class="footnoteref"><a href="javascript:;">2</a></sup> near <a href="/scp-0001">it</a></p>"""
        assertEquals(
            listOf(
                Block.Paragraph(
                    listOf(text("It hums"), Span.FootnoteRef(2), text(" near "), Span.Link("/scp-0001", listOf(text("it")))),
                ),
            ),
            parse(html),
        )
    }

    @Test
    fun `leaves the license box out of the story`() {
        assertEquals(emptyList<Block>(), parse("""<div class="licensebox"><p>Cite this page as</p></div>"""))
    }

    @Test
    fun `marks what it can't convert instead of dropping it`() {
        val block = parse("""<iframe src="https://example.org"></iframe>""").single()
        assertTrue(block is Block.Unsupported && "iframe" in block.html)
    }

    @Test
    fun `keeps a caption that has no paragraph, and separates several`() {
        val bare = """<div class="scp-image-block"><img src="a.jpg"><div class="scp-image-caption">A lamp.</div></div>"""
        assertEquals(listOf(Block.Image("a.jpg", listOf(text("A lamp.")))), parse(bare))
        val two = """<div class="scp-image-block"><img src="a.jpg">
            <div class="scp-image-caption"><p>One.</p><p>Two.</p></div></div>"""
        assertEquals(listOf(Block.Image("a.jpg", listOf(text("One."), Span.LineBreak, text("Two.")))), parse(two))
    }

    @Test
    fun `doesn't show a picture without an address`() {
        assertTrue(parse("""<div class="scp-image-block"><img></div>""").single() is Block.Unsupported)
    }

    @Test
    fun `doesn't lose a picture inside a heading or a caption`() {
        val heading = parse("""<h2>Logo <img src="logo.png"></h2>""").single()
        assertTrue(heading is Block.Unsupported && "logo.png" in heading.html)
        val caption = parse(
            """<div class="scp-image-block"><img src="a.jpg"><div class="scp-image-caption"><p>See <img src="b.png"></p></div></div>""",
        )
        assertEquals(listOf("a.jpg", "b.png"), caption.map { (it as Block.Image).src })
        assertEquals("See", (caption.first() as Block.Image).caption.plainText().trim())
    }

    @Test
    fun `doesn't lose list text outside the items`() {
        val html = "<ul><li>One</li><ul><li>Nested</li></ul></ul>"
        assertTrue("Nested" in parse(html).toString())
    }

    @Test
    fun `keeps text that ended up beside the content of a folded section`() {
        val html = """<div class="collapsible-block">
            <div class="collapsible-block-folded"><a class="collapsible-block-link">Open</a></div>
            <div class="collapsible-block-unfolded">
              <div class="collapsible-block-unfolded-link"><a class="collapsible-block-link">Close</a></div>
              <div class="collapsible-block-content"><p>Inside.</p></div>
              <p>Beside.</p> Loose.
            </div></div>"""
        val expected = listOf("Inside.", "Beside.", "Loose.").map { Block.Paragraph(listOf(text(it))) }
        assertEquals(listOf(Block.Collapsible("Open", "Close", expected)), parse(html))
    }

    @Test
    fun `leaves out rating buttons and scripts`() {
        val html = """<div style="text-align: right;"><div class="page-rate-widget-box"><span>rating: +1</span></div></div>
            <p>One.</p><script>var a = 1</script><style>p { color: red }</style>"""
        assertEquals(listOf(Block.Paragraph(listOf(text("One.")))), parse(html))
    }

    @Test
    fun `keeps the links to the neighbours`() {
        val html = """<div class="footer-wikiwalk-nav"><div style="text-align: center;">
            <p>« <a href="/scp-0001">SCP-0001</a> | SCP-0002</p></div></div>"""
        val link = Span.Link("/scp-0001", listOf(text("SCP-0001")))
        assertEquals(listOf(Block.Paragraph(listOf(text("« "), link, text(" | SCP-0002")))), parse(html))
    }

    @Test
    fun `keeps loose text in a list`() {
        val list = WikidotParser().parse("<ul>Before <b>all</b><li>One</li></ul>").single() as Block.ListBlock
        assertEquals(listOf("Before all", "One"), list.items.map { item -> item.joinToString { (it as Block.Paragraph).spans.plainText() } })
    }

    @Test
    fun `a hidden frame is no part of the page, a shown one is offered as the original`() {
        for (hidden in listOf(
            """<iframe src="//interwiki.scpwiki.com/styleFrame.html?priority=3" style="display: none"></iframe>""",
            """<iframe src="/scp-0000/html/abc" style="display: none"></iframe>""",
        )) {
            assertEquals(hidden, listOf(Block.Paragraph(listOf(text("Before.")))), parse("$hidden<p>Before.</p>"))
        }
        assertTrue(parse("""<iframe src="//interwiki.scpwiki.com/styleFrame.html"></iframe>""").single() is Block.Unsupported)
    }

    @Test
    fun `reads footnotes with their numbers and what is in them`() {
        val html = """
            <p>The lamp hums.<sup class="footnoteref"><a id="footnoteref-1" href="javascript:;" class="footnoteref">1</a></sup></p>
            <div class="footnotes-footer">
              <div class="title">Footnotes</div>
              <div class="footnote-footer" id="footnote-1"><a href="javascript:;">1</a>. Only at night.</div>
              <div class="footnote-footer" id="footnote-2"><a href="javascript:;">2</a>. See <a href="/scp-0001">the other one</a>.</div>
              <div class="footnote-footer" id="footnote-3"><a href="javascript:;">3</a>. First.<br>Second.</div>
            </div>"""
        assertEquals(
            listOf(
                Block.Paragraph(listOf(text("The lamp hums."), Span.FootnoteRef(1))),
                Block.Footnotes(
                    listOf(
                        Footnote(1, listOf(text("Only at night."))),
                        Footnote(2, listOf(text("See "), Span.Link("/scp-0001", listOf(text("the other one"))), text("."))),
                        Footnote(3, listOf(text("First."), Span.LineBreak, text("Second."))),
                    ),
                ),
            ),
            parse(html),
        )
    }

    @Test
    fun `a footnote holding a list keeps it, and the other notes stay notes`() {
        val notes = parse(
            """<div class="footnotes-footer"><div class="footnote-footer" id="footnote-1"><a href="javascript:;">1</a>. Only at night.</div>
            <div class="footnote-footer" id="footnote-2"><a href="javascript:;">2</a>. Seen by:<ul><li>Ann</li><li>Ben</li></ul></div></div>""",
        ).single()
        assertEquals(
            Block.Footnotes(
                listOf(
                    Footnote(1, listOf(text("Only at night."))),
                    Footnote(2, listOf(text("Seen by:")), listOf(Block.ListBlock(false, listOf(listOf(Block.Paragraph(listOf(text("Ann")))), listOf(Block.Paragraph(listOf(text("Ben")))))))),
                ),
            ),
            notes,
        )
    }

    @Test
    fun `a footnote without a number of its own is still kept`() {
        val notes = parse("""<div class="footnotes-footer"><div class="footnote-footer">Loose words.</div></div>""").single()
        assertEquals(Block.Footnotes(listOf(Footnote(1, listOf(text("Loose words."))))), notes)
    }

    @Test
    fun `a fold whose closed label is a whole notice shows the notice before it, and its open label leads what is inside`() {
        val html = """<div class="collapsible-block">
            <div class="collapsible-block-folded box"><h2><span>By Order of the Lamp Office</span></h2><p>Further notes are sealed.</p>
              <p>Please <a class="collapsible-block-link" href="javascript:;">show a pass</a> to read on.</p></div>
            <div class="collapsible-block-unfolded" style="display:none">
              <div class="collapsible-block-unfolded-link box"><h2><span>Pass Accepted</span></h2></div>
              <div class="collapsible-block-content"><p>Inside.</p></div>
            </div></div>"""
        val blocks = parse(html)
        assertEquals(listOf("By Order of the Lamp Office", "Further notes are sealed.", "Please show a pass to read on."), blocks.dropLast(1).map { it.text().trim() })
        assertTrue("the notice's link opens nothing outside", blocks.dropLast(1).none { it is Block.Paragraph && it.spans.any { s -> s is Span.Link } })
        val fold = blocks.last() as Block.Collapsible
        assertEquals("show a pass", fold.showLabel)
        assertEquals("show a pass", fold.hideLabel)
        assertEquals(listOf("Pass Accepted", "Inside."), fold.blocks.map { it.text().trim() })
        assertEquals(emptyList<String>(), lostWords("""<div id="page-content">$html</div>""", blocks))
    }

    @Test
    fun `a picture in the middle of a word leaves both halves, as on the page`() {
        val html = """<div id="page-content"><p>The lamp was seen by Bo C<a href="https://example.org/x.jpg"><img class="image" alt="x.jpg" src="https://example.org/x.jpg"/></a>arter at dusk.</p></div>"""
        assertEquals(emptyList<String>(), lostWords(html, WikidotParser().parse(html)))
    }

    @Test
    fun `a user's small picture between a word and the name is no gap in the words`() {
        val html = """<div id="page-content"><p>Thanks to<span class="printuser avatarhover"><a href="https://www.wikidot.com/user:info/ann-vale"><img alt="Ann Vale" class="small" src="https://www.wikidot.com/avatar.php?userid=1"/></a><a href="https://www.wikidot.com/user:info/ann-vale">Ann Vale</a></span> for the lamp.</p></div>"""
        assertEquals(emptyList<String>(), lostWords(html, WikidotParser().parse(html)))
    }
}
