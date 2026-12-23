package app.redacted.reader.parser

import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.parser.css.Styles
import app.redacted.reader.parser.css.readStyles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pages that nobody writes by accident. None may crash the app, hang it or get a script through. */
class HostilePageTest {
    private fun article(content: String, information: String = "", title: String = "SCP-0000"): Article = WikiPage().article(
        """<div id="page-title">$title</div><div id="page-content">$content</div><div id="page-info">$information</div>""",
        "scp-0000",
    )!!

    private fun depth(blocks: List<Block>): Int = blocks.maxOfOrNull {
        1 + when (it) {
            is Block.Quote -> depth(it.blocks)
            is Block.Collapsible -> depth(it.blocks)
            is Block.ListBlock -> it.items.maxOfOrNull(::depth) ?: 0
            else -> 0
        }
    } ?: 0

    private fun spanDepth(spans: List<Span>): Int = spans.maxOfOrNull {
        1 + when (it) {
            is Span.Bold -> spanDepth(it.spans)
            is Span.Italic -> spanDepth(it.spans)
            is Span.Link -> spanDepth(it.spans)
            else -> 0
        }
    } ?: 0

    /** On a thread with as little room as Android gives its workers. */
    private fun <T> onSmallStack(work: () -> T): T {
        var result: Result<T>? = null
        Thread(null, { result = runCatching(work) }, "small", 512 * 1024).apply {
            isDaemon = true
            start()
            join(5_000)
        }
        return (result ?: error("took longer than 5 s")).getOrThrow()
    }

    @Test
    fun `an impossible date is left out`() {
        listOf("time_99999999999999999", "time_-99999999999999999", "time_x", "time_").forEach {
            assertNull(it, article("<p>a</p>", "<span class=\"odate $it\">x</span>").updatedAt)
        }
    }

    @Test
    fun `10,000 nested quotes, folds and lists don't crash and keep their words`() {
        listOf(
            "<blockquote>" to "</blockquote>",
            "<ul><li>" to "</li></ul>",
            "<div>" to "</div>",
            "<div class=\"collapsible-block\"><div class=\"collapsible-block-content\">" to "</div></div>",
        ).forEach { (open, close) ->
            val page = onSmallStack { article(open.repeat(10_000) + "innermost" + close.repeat(10_000)) }
            assertTrue(open, depth(page.blocks) <= 128)
            assertTrue(open, "innermost" in page.blocks.toString())
        }
    }

    @Test
    fun `a page nested as deep as real ones keeps its table cells whole`() {
        // Some pages nest their parts over 100 levels deep, inside the wiki's own frame.
        val table = "<table><tr><th><strong>Lamp</strong></th><th><strong>Wick</strong></th></tr><tr><td>Oil</td><td>Moth</td></tr></table>"
        val page = onSmallStack { article("<div>".repeat(110) + table + "</div>".repeat(110)) }
        val found = page.blocks.flatMap { generateSequence(listOf(it)) { b -> b.flatMap { (it as? Block.Quote)?.blocks.orEmpty() }.ifEmpty { null } }.flatten() }
        val cells = found.filterIsInstance<Block.Table>().single().rows.first().map { cell -> cell.blocks.joinToString { "$it" } }
        assertTrue("$cells", cells.size == 2 && "Lamp" in cells[0] && "Wick" in cells[1])
    }

    @Test
    fun `thousands of nested parts with words for a touch at the bottom don't crash`() {
        val css = ".a .b { display: none } .a:hover .b { display: inline }"
        val html = "<p>" + "<span class=a>".repeat(3_000) + "lamp<span class=b>moth</span>" + "</span>".repeat(3_000) + "</p>"
        val beside = "<p>" + "<span class=a>lamp</span><span class=b>moth</span>".repeat(3_000) + "</p>"
        onSmallStack {
            val parser = { WikidotParser(styles = Styles(listOf(readStyles(css)))) }
            parser().parse("""<div id="page-content">$html</div>""")
            parser().parse("""<div id="page-content">$beside</div>""")
        }
    }

    @Test
    fun `10,000 nested bold and italic words don't crash`() {
        val page = onSmallStack { article("<p>" + "<b><i>".repeat(5_000) + "innermost") }
        val spans = (page.blocks.single() as Block.Paragraph).spans
        assertTrue("${spanDepth(spans)}", spanDepth(spans) <= 128)
        assertTrue("innermost" in spans.toString())
    }

    @Test
    fun `scripts, styles and forms never become text`() {
        val visible = article(
            """<p>Before.</p><script>steal()</script><style>p{}</style><iframe src="file:///etc/hosts">frame</iframe>
               <img src="x" onerror="steal()"><svg onload="steal()"><script>steal()</script></svg><p onclick="steal()">After.</p>""",
        ).blocks.filterNot { it is Block.Unsupported }.toString()
        assertFalse(visible, "steal" in visible)
        assertTrue(visible, "Before." in visible && "After." in visible)
    }

    @Test
    fun `a license box that runs on forever is read quickly`() {
        listOf(", and then ", "\" by ", "and ", " ").forEach {
            val box = """<div class="licensebox"><blockquote><p>"x" by ${it.repeat(300_000)}</p></blockquote></div>"""
            onSmallStack { article("<p>a</p>$box") }
        }
    }

    @Test
    fun `a huge number stays harmless`() {
        val page = article("<p>a<sup class=\"footnoteref\">99999999999999999999</sup></p>")
        assertEquals(Span.FootnoteRef(0), (page.blocks.single() as Block.Paragraph).spans.last())
    }

    @Test
    fun `parts shown at a touch inside each other don't make a page slow`() {
        val css = ".a:hover + .b { display: inline } .b { display: none }"
        val html = "<p><span class=a>lamp</span>" + "<span class=b>".repeat(3_000) + "moth" + "</span>".repeat(3_000) + "</p>"
        val inside = "<p>" + "<span class=a>lamp".repeat(1_500) + "<span class=b>moth</span>" + "</span><span class=b>wick</span>".repeat(1_500) + "</p>"
        listOf(html, inside).forEach { onSmallStack { WikidotParser(styles = Styles(listOf(readStyles(css)))).parse("""<div id="page-content">$it</div>""") } }
    }
}
