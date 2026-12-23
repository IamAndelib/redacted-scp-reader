package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.LogLine
import app.redacted.reader.model.Span
import app.redacted.reader.model.plainText
import app.redacted.reader.parser.css.Styles
import app.redacted.reader.parser.css.readStyles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Words that others take the place of when a reader touches them on the wiki. */
class SwapTest {
    private fun parse(html: String, css: String) = WikidotParser(styles = Styles(listOf(readStyles(css)))).parse("""<div id="page-content">$html</div>""")

    private fun line(html: String, css: String) = parse(html, css).single() as Block.Paragraph

    private val inside = ".note span { display: none } .note:hover span { display: inline }"

    @Test
    fun `words inside others that a touch shows take their place`() {
        val line = line("<p>The lamp <span class=note><span>was never lit</span><em>went out</em></span> at noon.</p>", inside)
        val swap = Span.Swap(listOf(Span.Italic(listOf(Span.Text("went out")))), listOf(Span.Text("was never lit")))
        assertEquals(listOf(Span.Text("The lamp "), swap, Span.Text(" at noon.")), line.spans)
        assertEquals("The lamp went out at noon.", line.spans.plainText())
    }

    @Test
    fun `the two sides may stand in either order, and be hidden by any means`() {
        val css = ".two .b { opacity: 0 } .two:hover .b { opacity: 1 } .two:hover .a { opacity: 0 }"
        val swap = Span.Swap(listOf(Span.Text("Lamp")), listOf(Span.Text("Moth")))
        assertEquals(listOf(swap), line("<p><span class=two><span class=a>Lamp</span><span class=b>Moth</span></span></p>", css).spans)
        assertEquals(listOf(swap), line("<p><span class=two><span class=b>Moth</span><span class=a>Lamp</span></span></p>", css).spans)
    }

    @Test
    fun `words shown by a touch on the ones before them are their other side`() {
        val css = ".pop { visibility: hidden } :is(.word):is(:hover) + .pop { visibility: visible }"
        listOf("", " ").forEach { gap ->
            val plain = line("<p>He said <span>lampe</span>$gap<span class=pop>lamp</span>.</p>", css.replace(":is(.word):is(:hover) + .pop", ".pop:hover"))
            assertEquals(Span.Swap(listOf(Span.Text("lampe")), listOf(Span.Text("lamp"))), plain.spans[1])
            val line = line("<p>He said <span class=word><em>lampe</em></span>$gap<span class=pop>lamp</span>.</p>", css)
            val swap = Span.Swap(listOf(Span.Italic(listOf(Span.Text("lampe")))), listOf(Span.Text("lamp")))
            assertEquals(listOf(Span.Text("He said "), swap), line.spans.take(2))
            assertEquals("He said lampe.", line.spans.plainText().replace(" .", "."))
        }
    }

    @Test
    fun `a name in a log has its other side too`() {
        val css = ".who .alt { display: none } .who:hover .main { display: none } .who:hover .alt { display: inline }"
        val who = "<span class=who><span class=main>Keeper</span><span class=alt>The Moth</span></span>"
        val blocks = parse("<p>[BEGIN LOG]</p><p><strong>$who:</strong> Lamp.</p><p><strong>Wick:</strong> Out.</p><p><strong>$who:</strong> Lit.</p><p><strong>Wick:</strong> Out again.</p><p>[END LOG]</p>", css)
        val first = (blocks.single() as Block.Log).lines.first { it is LogLine.Said } as LogLine.Said
        assertEquals("Keeper", first.speaker)
        assertEquals(listOf(Span.Swap(listOf(Span.Text("Keeper")), listOf(Span.Text("The Moth")))), first.written)
    }

    @Test
    fun `hidden words with none to touch in their place stay an offer of the original`() {
        val css = ".tip { display: none } .say:hover .tip { display: inline } .dark { color: transparent } .dark:hover { color: red }"
        assertTrue(parse("<p class=say>It hums<span class=tip> loudly</span>.</p>", css).single() is Block.Unsupported)
        assertTrue(parse("<p><span class=dark>All of it hides.</span></p>", css).single() is Block.Unsupported)
        assertTrue(parse("<p><strong>Keeper:</strong> <span class=dark>unknown</span></p>", css).single() is Block.Unsupported)
        val note = ".box + .pop { display: none } .box:hover + .pop { display: inline }"
        val besideBox = parse("<div class=box><p>It hums.</p></div><span class=pop>Wrong lamp.</span>", note)
        assertTrue("$besideBox", besideBox.last() is Block.Unsupported && besideBox.size == 2)
        val beside = "<p class=say>It hums<span class=tip> loudly</span>, <span class=note><span>was never lit</span>out</span>.</p>"
        assertTrue(parse(beside, css + inside).single() is Block.Unsupported)
    }

    @Test
    fun `a link or bold words that are the other side themselves stay so`() {
        val css = ".pop { visibility: hidden } .word:hover + .pop { visibility: visible } .note .in { display: none } .note:hover .in { display: inline }"
        val link = Span.Link("/scp-0001", listOf(Span.Text("lamp")))
        val beside = line("<p><span class=word>lampe</span><a class=pop href=/scp-0001>lamp</a></p>", css)
        assertEquals(listOf(Span.Swap(listOf(Span.Text("lampe")), listOf(link))), beside.spans)
        val inside = line("<p><span class=note>Lampe<strong class=in>lamp</strong></span></p>", css)
        assertEquals(listOf(Span.Swap(listOf(Span.Text("Lampe")), listOf(Span.Bold(listOf(Span.Text("lamp")))))), inside.spans)
    }

    @Test
    fun `an other side without a word to show is none`() {
        val css = ".pop { visibility: hidden } .word:hover + .pop { visibility: visible }"
        val line = line("<p><span class=word>Lamp</span><span class=pop><span style=\"display:none\">moth</span></span></p>", css)
        assertTrue("${line.spans}", line.spans.none { it is Span.Swap } && line.spans.plainText() == "Lamp")
    }

    @Test
    fun `sides written inside each other with the same words under them are one swap`() {
        val css = ".who .alt { display: none } .who:hover .main { display: none } .who:hover .alt { display: inline }"
        val inner = "<span class=who><span class=main>Keeper</span><span class=alt>The Moth</span></span>"
        val line = line("<p>Absent: <span class=who><span class=main>$inner</span><span class=alt>The Moth</span></span></p>", css)
        assertEquals(Span.Swap(listOf(Span.Text("Keeper")), listOf(Span.Text("The Moth"))), line.spans.last())
    }
}
