package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Footnote
import app.redacted.reader.model.Span
import app.redacted.reader.model.plainText
import app.redacted.reader.parser.css.Styles
import app.redacted.reader.parser.css.readStyles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the wiki hides from its readers stays hidden. The HTML copies Wikidot's structure; the words are made up. */
class HiddenTest {
    private fun parse(html: String, css: String = "") = WikidotParser(styles = Styles(listOf(readStyles(css)))).parse("""<div id="page-content">$html</div>""")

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

    @Test
    fun `leaves out what the page's own CSS hides, its rows and points too`() {
        val css = ".hush, .wick, .moth { display: none }"
        assertEquals(listOf(said("It hums.")), parse("""<p>It hums.</p><div class="hush"><p>Secret.</p></div>""", css))
        val table = parse("""<table><tr><td>Lamp</td><td class="wick">Wick</td></tr></table><ul><li>Oil</li><li class="moth">Moth</li></ul>""", css)
        assertFalse("$table", "Wick" in "$table" || "Moth" in "$table")
    }

    @Test
    fun `leaves out what no one can see, by its own style or the page's`() {
        assertEquals(emptyList<Block>(), parse("""<div style="opacity: 0"><p>Secret.</p></div><div class="x"><p>Secret.</p></div>""", ".x { height: 0; overflow: hidden }"))
        val line = parse("""<p>It hums <span class="c">secret</span>here.</p>""", ".c { color: transparent }").single() as Block.Paragraph
        assertEquals("It hums here.", line.spans.plainText())
    }

    @Test
    fun `reads the words before and after write`() {
        val line = parse("""<p class="n">the lamp hums</p>""", ".n::before { content: \"Note: \" }").single() as Block.Paragraph
        assertEquals("Note: the lamp hums", line.spans.plainText())
    }

    @Test
    fun `offers from the original what a touch or a check shows on the wiki, as it can't be touched here`() {
        val css = ".paper .inside { display: none } .paper:hover .inside { display: block } .tip { display: none } .say:hover .tip { display: inline }"
        val blocks = parse("""<div class="paper"><p class="inside">Shown on a touch.</p></div><p class="say">It hums<span class="tip"> loudly</span>.</p>""", css)
        assertEquals(listOf("Shown on a touch.", "It hums loudly."), blocks.map { (it as? Block.Unsupported)?.hint ?: it.toString() })
        assertFalse(blocks.toString(), "data-css" in blocks.toString())
    }

    @Test
    fun `a list fold whose body the page's CSS closes still opens in the reader`() {
        val html = """<div class="colmod-block"><ul><li class="folded"><div class="colmod-link-top"><a>+ Open</a><a>- Close</a></div>
            <div class="colmod-content"><p>Inside.</p></div></li></ul></div>"""
        val css = "li.folded > .colmod-content, li.folded > .colmod-link-top a + a { display: none }"
        assertEquals(listOf(Block.Collapsible("+ Open", "- Close", listOf(said("Inside.")))), parse(html, css))
        // A fold inside a fold is offered from the original whole, with what is inside the folds.
        val nested = html.replace("<p>Inside.</p>", html.replace("Inside.", "Deeper inside."))
        val offered = parse(nested, css).single() as Block.Unsupported
        assertTrue(offered.html, "Deeper inside." in offered.html)
    }

    @Test
    fun `keeps the narrow copy of a shared component's pair, as a phone shows it`() {
        val blocks = parse("""<div class="desktop-aim"><blockquote><p>Lamp, the wide copy.</p></blockquote></div><blockquote class="mobile-aim"><p>Lamp.</p></blockquote>""")
        assertEquals(listOf(Block.Quote(listOf(said("Lamp.")))), blocks)
    }

    @Test
    fun `a picture's close button for full screen is no part of its caption`() {
        val html = """<div class="scp-image-block block-center"><img src="https://example.org/lamp.jpg"><div class="scp-image-caption"><p>A lamp.</p></div><div class="mobile-exit">✖</div></div>"""
        assertTrue("${parse(html)}", parse(html).single() is Block.Image)
    }

    @Test
    fun `the page's own rules win over what a shared component hides`() {
        assertEquals(listOf(Block.Quote(listOf(said("Shown.")))), parse("""<blockquote class="desktop-aim"><p>Shown.</p></blockquote>""", ".desktop-aim { display: block }"))
    }

    @Test
    fun `words hidden at rest and shown by a touch are offered`() {
        val css = ".s { visibility: hidden } .s:hover { visibility: visible }"
        val blocks = parse("<div class=s><p>Touch to read.</p></div><p>After.</p>", css)
        assertTrue(blocks.first().toString(), blocks.first() is Block.Unsupported)
        assertEquals(said("After."), blocks.last())
        val line = parse("<p>Before <span class=s>secret</span> after.</p>", ".s { color: transparent } .s:hover { color: red }")
        assertTrue(line.single().toString(), line.single() is Block.Unsupported)
    }

    @Test
    fun `a picture the page makes invisible is left out`() {
        assertEquals(listOf(said("Before.")), parse("""<p>Before.</p><div style="visibility: hidden"><img src="https://example.org/a.jpg"></div>"""))
    }

    @Test
    fun `a picture keeps its place when the page hides its caption`() {
        val html = """<div class="scp-image-block"><img src="https://example.org/a.jpg"><div class="scp-image-caption" style="display:none"><p>Gone words</p></div></div>"""
        val image = parse(html).single()
        assertTrue(image.toString(), image is Block.Image && image.caption.isEmpty())
    }
}
