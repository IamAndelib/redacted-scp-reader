package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.model.plainText
import app.redacted.reader.parser.css.Styles
import app.redacted.reader.parser.css.readStyles
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pages that type themselves out, each line in a box of its own. Made-up words. */
class TypedLinesTest {
    // On a narrow screen such pages let their lines wrap; the animation stays.
    private val css = """.typed { overflow: hidden; white-space: nowrap; width: 0; animation: typing 0.5s steps(40, end) forwards }
        @media (max-width: 480px) { .typed { white-space: normal; width: auto } }
        @keyframes typing { from { width: 0 } to { width: 100% } }"""

    private fun parse(html: String) = WikidotParser(styles = Styles(listOf(readStyles(css)))).parse("""<div id="page-content">$html</div>""")

    private fun typed(vararg lines: String) = lines.joinToString("\n") { """<div class="typed"><p>$it</p></div>""" }

    private fun lines(html: String) = parse(html).map { listOf(it).plainText().trim() }

    @Test
    fun `lines that stop in the middle of a sentence are one paragraph`() {
        assertEquals(
            listOf("Only keepers may enter.", "You need at least two keys of Brass, and may not fear the dark, Stairs, or lamps.", "Bring this:"),
            lines(typed("Only keepers may enter.", "You need at least two keys of", "Brass, and may not fear the dark,", "Stairs, or lamps.", "Bring this:")),
        )
    }

    @Test
    fun `a line keeps its look when it goes on`() {
        fun bold(words: String) = Span.Bold(listOf(Span.Text(words)))
        assertEquals(
            listOf(Block.Paragraph(listOf(bold("Who enters may end"), Span.Text(" "), bold("in the well.")))),
            parse(typed("<strong>Who enters may end</strong>", "<strong>in the well.</strong>")),
        )
    }

    @Test
    fun `what a terminal, a chat or a form types stays in lines`() {
        listOf(
            listOf("> open lamp 7", "[Opening]", "Lamp level: 5", "> close lamp 7", "████", "Closed."),
            listOf("are you there", "wait", "yes"),
            listOf("Ann: are you there", "Bob Vale: wait.", "Item: lamp", "Kept in: the well."),
        ).forEach { assertEquals(it, lines(typed(*it.toTypedArray()))) }
    }

    @Test
    fun `a line that a link leads to, that holds a note or that the page hides stays by itself`() {
        fun around(second: String) = lines("""<div class="typed"><p>The lamp</p></div>$second""").first()
        assertEquals("The lamp hums.", around(typed("hums.")))
        listOf(
            """<div class="typed" id="u-hum"><p>hums.</p></div>""",
            """<div class="typed"><p style="display: none">hums.</p></div>""",
            typed("""hums<a href="/well">.</a>"""),
        ).forEach { assertEquals(it, "The lamp", around(it)) }
        val note = """The lamp hums.<sup class="footnoteref"><a href="javascript:;">1</a></sup>"""
        assertEquals(2, parse(typed(note, "It stays on.")).size)
    }

    @Test
    fun `boxes that don't type stay apart, and so do words between typed ones`() {
        val said = listOf("are you there", "wait")
        assertEquals(said, lines(said.joinToString("") { """<div class="said"><p>$it</p></div>""" }))
        assertEquals(listOf("The lamp", "hums", "at night."), lines(typed("The lamp") + "hums" + typed("at night.")))
    }
}
