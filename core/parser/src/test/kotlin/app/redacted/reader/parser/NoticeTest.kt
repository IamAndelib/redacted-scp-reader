package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.parser.css.Styles
import app.redacted.reader.parser.css.readStyles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Orders that a page draws over a seal: the wiki stacks their parts on each other. */
class NoticeTest {
    private val css = ".orderwrapper { position: relative } .ordertitle, .itemno { position: absolute; top: 20px }"

    private fun parse(html: String) = WikidotParser(styles = Styles(listOf(readStyles(css)))).parse("""<div id="page-content">$html</div>""")

    private val title = """<div class="ordertitle"><h1 id="toc0"><span>BY ORDER OF THE SHED</span></h1></div>"""

    @Test
    fun `an order is a title and the lines under it, its number last`() {
        val html = """<div class="orderwrapper">$title<div class="orderdescription"><br/><br/><h1><span>THE LAMP IS OUT</span></h1>
            <p>Nobody lights it.</p></div><div class="itemno"><h1><span>0000</span></h1></div></div>"""
        val lines = listOf(listOf(Span.Bold(words("THE LAMP IS OUT"))), words("Nobody lights it."), listOf(Span.Bold(words("0000"))))
        assertEquals(listOf(Block.Notice(words("BY ORDER OF THE SHED"), lines.map(Block::Paragraph))), parse(html))
    }

    @Test
    fun `an order without a title, or with more than words in it, loses nothing`() {
        val bare = parse("""<div class="orderwrapper"><div class="orderdescription"><p>Nobody lights it.</p></div></div>""")
        assertEquals(listOf(Block.Paragraph(words("Nobody lights it."))), bare)
        val picture = """<div class="orderwrapper"><div class="ordertitle"><img src="https://example.org/lamp.png"><p>Lamp</p></div></div>"""
        assertTrue("${parse(picture)}", parse(picture).let { "lamp.png" in "$it" && "Lamp" in "$it" })
    }

    private fun words(text: String) = listOf(Span.Text(text))

    @Test
    fun `words that stand in the order itself stay one line`() {
        val order = parse("""<div class="orderwrapper">$title See <strong>lamp</strong> 1</div>""").single() as Block.Notice
        assertEquals(1, order.blocks.size)
        assertTrue("$order", "lamp" in order.toString())
    }
}
