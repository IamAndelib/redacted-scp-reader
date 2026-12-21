package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Footnote
import app.redacted.reader.model.Span
import app.redacted.reader.model.plainText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the wiki hides from its readers stays hidden. The HTML copies Wikidot's structure; the words are made up. */
class HiddenTest {
    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")

    private fun said(value: String) = Block.Paragraph(listOf(Span.Text(value)))

    @Test
    fun `leaves out a block the page hides, such as its theme's code`() {
        val html = """<p>It hums.</p><div style="display: none"><div class="code"><pre>#page { color: red; }</pre></div></div><p>It stops.</p>"""
        assertEquals(listOf(said("It hums."), said("It stops.")), parse(html))
    }

    @Test
    fun `leaves out hidden words inside a line`() {
        val line = parse("""<p>It hums <span style="display:none;">{${'$'}note}</span>here.</p>""").single() as Block.Paragraph
        assertEquals("It hums here.", line.spans.plainText())
    }

    @Test
    fun `leaves out a hidden picture meant for lists of pages`() {
        val html = """<div style="display:none"><div class="scp-image-block block-center"><img src="https://example.org/thumb.jpg"><div class="scp-image-caption"><p>A lamp.</p></div></div></div>"""
        assertEquals(emptyList<Block>(), parse(html))
    }

    @Test
    fun `keeps the notes of a footnote list the page hides, since their numbers still open them`() {
        val html = """<p>It hums<sup class="footnoteref"><a href="javascript:;">1</a></sup>.</p>
            <div style="display:none;"><div class="footnotes-footer"><div class="title">Footnotes</div>
            <div class="footnote-footer" id="footnote-1"><a href="javascript:;">1</a>. At night.</div></div></div>"""
        val notes = parse(html).filterIsInstance<Block.Footnotes>().single()
        assertEquals(listOf(Footnote(1, listOf(Span.Text("At night.")))), notes.notes)
    }

    @Test
    fun `still reads the credits window under a hidden part, since every file shows its authors`() {
        val html = """<p>It hums.</p><div style="display:none"><div id="u-credit-view"><div class="modalcontainer"><div class="modalbox">
            <div class="credit first"><p><strong>Author:</strong> Ann Vale</p></div></div></div></div></div>"""
        val about = parse(html).last()
        assertTrue("$about", about is Block.Collapsible && about.toString().contains("Ann Vale"))
    }

    @Test
    fun `the last word on display counts, as in a browser`() {
        assertEquals(listOf(said("Shown again.")), parse("""<div style="display: none; display: block"><p>Shown again.</p></div>"""))
        assertEquals(emptyList<Block>(), parse("""<div style="display: block; display: none"><p>Hidden again.</p></div>"""))
    }

    @Test
    fun `leaves out hidden rows and cells of a table`() {
        val html = """<table><tr><td>Lamp</td><td style="display:none">Wick</td></tr><tr style="display:none"><td>Moth</td></tr><tr><td>Oil</td></tr></table>"""
        val table = parse(html).single() as Block.Table
        val words = table.rows.map { row -> row.map { cell -> cell.blocks.joinToString { it.toString() } } }.toString()
        assertTrue(words, "Lamp" in words && "Oil" in words)
        assertFalse(words, "Wick" in words || "Moth" in words)
        assertEquals(listOf(1, 1), table.rows.map { it.size })
    }

    @Test
    fun `leaves out hidden points of a list`() {
        val list = parse("""<ul><li>Lamp</li><li style="display:none">Moth</li><li>Oil</li></ul>""").single()
        assertTrue("$list", "Lamp" in "$list" && "Oil" in "$list")
        assertFalse("$list", "Moth" in "$list")
    }

    @Test
    fun `still opens what folds and tabs hide until they are chosen`() {
        val html = """
            <div class="collapsible-block">
              <div class="collapsible-block-folded"><a class="collapsible-block-link">+ Open</a></div>
              <div class="collapsible-block-unfolded" style="display:none">
                <div class="collapsible-block-unfolded-link"><a class="collapsible-block-link">- Close</a></div>
                <div class="collapsible-block-content"><p>Inside.</p></div>
              </div>
            </div>
            <div class="yui-navset"><ul class="yui-nav"><li class="selected"><a><em>One</em></a></li><li><a><em>Two</em></a></li></ul>
            <div class="yui-content"><div id="wiki-tab-0-0"><p>First.</p></div><div id="wiki-tab-0-1" style="display:none"><p>Second.</p></div></div></div>"""
        val blocks = parse(html)
        assertEquals(listOf(said("Inside.")), (blocks[0] as Block.Collapsible).blocks)
        assertEquals(listOf(listOf(said("First.")), listOf(said("Second."))), (blocks[1] as Block.Tabs).tabs.map { it.blocks })
    }
}
