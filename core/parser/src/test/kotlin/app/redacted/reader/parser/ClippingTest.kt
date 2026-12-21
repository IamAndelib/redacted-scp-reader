package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.model.plainText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A newspaper cutting drawn with the wiki's own boxes. The structure is copied from a real page, the words are made up. */
class ClippingTest {
    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")

    private fun line(size: String, words: String) = """<div class="unmargined" style="font-size: $size; margin: 2px 0 5px;"><p>$words</p></div>"""

    private val dateline = """<div class="unmargined" style="font-family: serif; font-size: 125%; border-top-style: solid; border-bottom-style: solid;">
        <table style="border: none; width: 100%;"><tr><td>Price two cents</td><td style="text-align: center;">Third of May, 1962.</td><td style="text-align: right;"></td></tr></table></div>"""

    private fun box(inside: String) = """<div style="border: solid 3px #444444; width: 85%; padding: 1px 15px; margin: auto;"><div style="text-align: center">$inside</div><p>The lamp was seen again on Tuesday.</p></div>"""

    @Test
    fun `a box with a masthead, a dateline between rules and headlines is a clipping`() {
        val clipping = parse(box(line("450%", "The Evening Lamp") + line("250%", "Since the first light") + dateline + line("350%", "Lamp hums all night") + line("280%", "Neighbours cannot sleep"))).single() as Block.Clipping
        assertEquals("The Evening Lamp", clipping.masthead.plainText())
        assertEquals("Since the first light", clipping.subtitle.plainText())
        assertEquals(listOf("Price two cents", "Third of May, 1962."), clipping.dateline.map { it.plainText() })
        assertEquals(listOf("Lamp hums all night", "Neighbours cannot sleep"), clipping.headlines.map { it.plainText() })
        assertEquals("The lamp was seen again on Tuesday.", (clipping.body.single() as Block.Paragraph).spans.plainText())
    }

    @Test
    fun `a story line holding only a footnote's number keeps it`() {
        val mark = """<p><sup class="footnoteref"><a id="footnoteref-1" href="javascript:;" class="footnoteref">1</a></sup></p>"""
        val html = """<div style="border: solid 3px #444444;"><div style="text-align: center">${line("450%", "The Evening Lamp")}$dateline${line("380%", "Lamp hums")}</div>$mark</div>"""
        val clipping = parse(html).single() as Block.Clipping
        assertEquals(listOf<Span>(Span.FootnoteRef(1)), (clipping.body.single() as Block.Paragraph).spans)
    }

    @Test
    fun `lines below the head are the story, with its picture`() {
        val story = """<div class="unmargined" style="font-size: 80%; border-top-style: solid; border-bottom-style: solid;"><img alt="lamp.jpg" class="image" src="https://scp-wiki.wdfiles.com/local--files/scp-0000/lamp.jpg"/><br/><em>The lamp at night</em></div>""" +
            """<div class="unmargined" style="font-family: serif"><p>Officials say the lamp hums.</p></div>"""
        val html = """<div style="border: solid 3px #444444;"><div style="text-align: center">${line("450%", "The Evening Lamp")}$dateline${line("380%", "Lamp hums")}</div>$story</div>"""
        val clipping = parse(html).single() as Block.Clipping
        assertEquals(listOf("Lamp hums"), clipping.headlines.map { it.plainText() })
        val words = clipping.body.joinToString(" ") { it.text() }
        assertTrue(words, words.contains("The lamp at night") && words.contains("Officials say the lamp hums."))
    }

    @Test
    fun `without a dateline the lines are only a frame, and every word shows`() {
        val blocks = parse(box(line("450%", "The Evening Lamp") + line("280%", "Neighbours cannot sleep")))
        assertTrue(blocks.none { it is Block.Clipping || it is Block.Unsupported })
        assertEquals(3, blocks.size)
    }

    private fun lost(html: String) = """<div id="page-content">$html</div>""".let { page -> lostWords(page, parse(html)) }

    @Test
    fun `a dateline with a heading cell or words beside its table loses none of them`() {
        val withHeading = dateline.replace("<td>Price two cents</td>", "<th>Late edition</th>")
        assertEquals(emptyList<String>(), lost(box(line("450%", "The Evening Lamp") + withHeading + line("350%", "Lamp hums all night"))))
        val withWords = dateline.replace("</table>", "</table>Printed at dawn")
        assertEquals(emptyList<String>(), lost(box(line("450%", "The Evening Lamp") + withWords + line("350%", "Lamp hums all night"))))
    }

    @Test
    fun `a head line with words beside its paragraph loses none of them`() {
        val mixed = """<div class="unmargined" style="font-size: 450%;"><p>The Evening Lamp</p>Founded on a hill</div>"""
        assertEquals(emptyList<String>(), lost(box(mixed + dateline + line("350%", "Lamp hums all night"))))
    }

    @Test
    fun `what stands between the head lines stays where it is`() {
        val blocks = parse(box(line("450%", "The Evening Lamp") + dateline + "<p>Read on page two.</p>" + line("350%", "Lamp hums all night")))
        val words = blocks.joinToString(" ") { it.text() }
        assertTrue(words, words.indexOf("Read on page two.") < words.indexOf("Lamp hums all night"))
    }
}
