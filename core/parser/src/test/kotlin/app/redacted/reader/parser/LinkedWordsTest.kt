package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.marks
import app.redacted.reader.model.plainText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Links that lead to other words of the same page. The HTML copies the wiki's structure; the words are made up. */
class LinkedWordsTest {
    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")

    @Test
    fun `a link leads to the words after its mark, whatever they stand in`() {
        val see = """<p>See <a href="#A2">Addendum 2</a>.</p><p>It hums.</p>"""
        assertEquals(listOf(2), parse("""$see<p><a name="A2"></a><strong>Addendum 2:</strong> It stopped.</p>""").marks()["A2"])
        assertEquals(listOf(3), parse("""$see<div id="u-A2"></div><hr><h2><span>Second</span></h2><p>It stopped.</p>""").marks()["A2"])
        assertEquals(listOf(2, 1), parse("""$see<blockquote><p>One.</p><p id="A2">Two.</p></blockquote>""").marks()["A2"])
        assertEquals(listOf(2, 1, 0), parse("""$see<ul><li>One.</li><li><a name="A2"></a>Two.</li></ul>""").marks()["A2"])
        assertEquals(listOf(2), parse("""$see<table><tr><td>One.</td><td id="A2">Two.</td></tr></table>""").marks()["A2"])
    }

    @Test
    fun `a mark on a fold leads to what is inside, not to its label`() {
        val fold = """<div class="collapsible-block" id="log"><div class="collapsible-block-folded"><a class="collapsible-block-link" href="javascript:;">+ Log</a></div>
            <div class="collapsible-block-unfolded" style="display:none"><div class="collapsible-block-unfolded-link"><a class="collapsible-block-link" href="javascript:;">- Log</a></div>
            <div class="collapsible-block-content"><p>It hums.</p></div></div></div>"""
        val blocks = parse("""<p>See <a href="#log">the log</a>.</p>$fold""")
        assertEquals(listOf(1, 0), blocks.marks()["log"])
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
    fun `a mark the page doesn't have, or hides, leads to no other words`() {
        val see = """<p>See <a href="#gone">it</a>.</p>"""
        fun marks(html: String) = parse("$see$html<p>It hums.</p>").marks()
        assertEquals(emptyMap<String, List<Int>>(), marks(""))
        assertEquals(emptyMap<String, List<Int>>(), marks("""<div id="gone" style="display: none"><p>Not shown.</p></div>"""))
        assertEquals(emptyMap<String, List<Int>>(), marks("""<div style="display: none"><p id="gone">Not shown.</p></div>"""))
        assertEquals("nothing comes after it", emptyMap<String, List<Int>>(), parse("""$see<p>It hums.</p><a name="gone"></a>""").marks())
    }

    @Test
    fun `marks on a log's lines and name are kept`() {
        val see = """<p>See <a href="#name">the log</a> and <a href="#line">the answer</a>.</p>"""
        val log = """<blockquote><p id="name"><strong>Interview Log 1</strong></p><p><strong>Vale:</strong> Is it dark?</p>
            <p><strong>Moss</strong><span id="line">: It was.</span></p><p><strong>Vale:</strong> And then?</p>
            <p><strong>Moss:</strong> Then the lamp came on.</p><p><strong>Vale:</strong> Thank you.</p></blockquote>"""
        val blocks = parse(see + log)
        assertEquals(setOf("name", "line"), blocks.marks().keys)
        assertTrue("$blocks", blocks.any { it is Block.Log })
    }
}
