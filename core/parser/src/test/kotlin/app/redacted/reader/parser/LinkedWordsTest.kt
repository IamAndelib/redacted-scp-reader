package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.model.placeOf
import app.redacted.reader.model.plainText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Links that lead to other words of the same page. The HTML copies the wiki's structure; the words are made up. */
class LinkedWordsTest {
    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")

    private fun link(blocks: List<Block>) = (blocks.first() as Block.Paragraph).spans.filterIsInstance<Span.Link>().single().href

    @Test
    fun `a link leads to the words after its mark, whatever they stand in`() {
        val see = """<p>See <a href="#A2">Addendum 2</a>.</p><p>It hums.</p>"""
        assertEquals(listOf(2), parse("""$see<p><a name="A2"></a><strong>Addendum 2:</strong> It stopped.</p>""").placeOf("A2"))
        assertEquals(listOf(3), parse("""$see<div id="u-A2"></div><hr><h2><span>Second</span></h2><p>It stopped.</p>""").placeOf("A2"))
        assertEquals(listOf(2, 1), parse("""$see<blockquote><p>One.</p><p id="A2">Two.</p></blockquote>""").placeOf("A2"))
        assertEquals(listOf(2, 1, 0), parse("""$see<ul><li>One.</li><li><a name="A2"></a>Two.</li></ul>""").placeOf("A2"))
        assertEquals(listOf(2), parse("""$see<table><tr><td>One.</td><td id="A2">Two.</td></tr></table>""").placeOf("A2"))
    }

    @Test
    fun `a mark on a fold leads to what is inside, not to its label`() {
        val fold = """<div class="collapsible-block" id="log"><div class="collapsible-block-folded"><a class="collapsible-block-link" href="javascript:;">+ Log</a></div>
            <div class="collapsible-block-unfolded" style="display:none"><div class="collapsible-block-unfolded-link"><a class="collapsible-block-link" href="javascript:;">- Log</a></div>
            <div class="collapsible-block-content"><p>It hums.</p></div></div></div>"""
        val blocks = parse("""<p>See <a href="#log">the log</a>.</p>$fold""")
        assertEquals(listOf(1, 0), blocks.placeOf("log"))
        assertEquals("+ Log", (blocks[1] as Block.Collapsible).showLabel)
    }

    @Test
    fun `the words themselves stay as they were`() {
        val words = """<p>One.<br><span id="A2"> Two</span> <em>three</em>.</p><p id="A3">
             It hums.</p>"""
        val plain = """<p>See <a href="#gone">it</a>.</p>$words"""
        val marked = """<p><a href="#A2">See</a> <a href="#A3">it</a>.</p>$words"""
        fun said(html: String) = parse(html).map { (it as Block.Paragraph).spans.plainText() }
        assertEquals(said(plain), said(marked))
    }

    @Test
    fun `a link to a mark the page doesn't have leads nowhere`() {
        val lost = parse("""<p>See <a href="#gone">it</a>.</p><p>It hums.</p>""")
        assertEquals("#", link(lost))
        assertNull(lost.placeOf("gone"))
        assertEquals("nothing comes after it", "#", link(parse("""<p>See <a href="#end">it</a>.</p><p>It hums.</p><a name="end"></a>""")))
        assertEquals("#A", link(parse("""<p>See <a href="#A">it</a>.</p><p id="u-A">It hums.</p>""")))
    }
}
