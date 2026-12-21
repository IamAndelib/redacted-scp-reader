package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.model.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The structures are the wiki's code boxes, tab views and page lists; the words are made up. */
class CodeTabsTest {
    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")

    @Test
    fun `code keeps its lines and spaces, also when coloured`() {
        val coloured = """<div class="code"><div class="hl-main"><pre><span class="hl-identifier">.lamp</span><span class="hl-code"> </span><span class="hl-brackets">{</span>
<span class="hl-code">    color: dim;</span>
<span class="hl-brackets">}</span></pre></div></div>"""
        assertEquals(listOf(Block.Code(".lamp {\n    color: dim;\n}")), parse(coloured))
        assertEquals(
            listOf(Block.Code("if lamp:\n  hum()")),
            parse(
                """<div class="code"><pre><code>if lamp:
  hum()</code></pre></div>""",
            ),
        )
    }

    @Test
    fun `tabs keep their names and what each holds`() {
        val tabs = parse(
            """<div class="yui-navset" id="wiki-tabview-1"><ul class="yui-nav"><li class="selected"><a href="javascript:;"><em>Log</em></a></li><li><a href="javascript:;"><em>Notes</em></a></li></ul>
               <div class="yui-content"><div id="wiki-tab-0-0"><p>It hums.</p></div><div id="wiki-tab-0-1" style="display:none"><p>Twice.</p><p>Then not.</p></div></div></div>""",
        )
        assertEquals(
            listOf(
                Block.Tabs(
                    listOf(
                        Tab("Log", listOf(Block.Paragraph(listOf(Span.Text("It hums."))))),
                        Tab("Notes", listOf(Block.Paragraph(listOf(Span.Text("Twice."))), Block.Paragraph(listOf(Span.Text("Then not."))))),
                    ),
                ),
            ),
            tabs,
        )
    }

    @Test
    fun `tabs whose names and contents don't match are kept as they are`() {
        val odd =
            parse(
                """<div class="yui-navset"><ul class="yui-nav"><li><a><em>One</em></a></li></ul><div class="yui-content"><div><p>A</p></div><div><p>B</p></div></div></div>""",
            )
        assertTrue(odd.single() is Block.Unsupported)
    }

    @Test
    fun `a page list is what its items hold`() {
        val blocks =
            parse(
                """<div class="list-pages-box"><div class="list-pages-item"><p>It hums.</p><p><a href="/scp-0001">Next</a></p></div><div class="list-pages-item"><p>Again.</p></div></div>""",
            )
        assertEquals(3, blocks.size)
        assertTrue(blocks.none { it.hasUnsupported() })
    }

    @Test
    fun `no words are lost`() {
        val html = """<div id="page-content"><div class="code"><pre><code>hum()</code></pre></div>
            <div class="yui-navset"><ul class="yui-nav"><li><a href="javascript:;"><em>Log</em></a></li></ul><div class="yui-content"><div><p>It hums.</p></div></div></div>
            <div class="list-pages-box"><div class="list-pages-item"><p>Again.</p></div></div></div>"""
        assertEquals(emptyList<String>(), lostWords(html, WikidotParser().parse(html)))
    }

    @Test
    fun `paragraphs a tab set swallowed because it was left open follow the tabs`() {
        val html = """<div class="yui-navset"><ul class="yui-nav"><li><a href="javascript:;"><em>Log</em></a></li></ul>
            <div class="yui-content"><div><p>It hums.</p></div></div><script>hum()</script><p>After one.</p><p>After two.</p></div>"""
        val said = { words: String -> Block.Paragraph(listOf(Span.Text(words))) }
        assertEquals(listOf(Block.Tabs(listOf(Tab("Log", listOf(said("It hums."))))), said("After one."), said("After two.")), parse(html))
    }
}
