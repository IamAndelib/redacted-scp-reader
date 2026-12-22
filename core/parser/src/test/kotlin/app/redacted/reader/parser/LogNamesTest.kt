package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.LogLine
import app.redacted.reader.model.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Links and footnote numbers in a log's names and markers. The structure is copied from real pages, the words are made up. */
class LogNamesTest {
    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")

    private fun mark(number: Int) = """<sup class="footnoteref"><a class="footnoteref" href="javascript:;" id="footnoteref-$number">$number</a></sup>"""

    /** An exchange in a quote; [first] is its first line, up to the words Dr. Vale says. */
    private fun log(first: String, before: String = "", after: String = "") = parse(
        "<blockquote>$before<p>$first What did you hear?</p><p><strong>D-1001:</strong> Rain.</p>" +
            "<p><strong>Dr. Vale:</strong> Indoors?</p><p><strong>D-1001:</strong> Yes.</p>$after</blockquote>",
    ).filterIsInstance<Block.Log>().single()

    private fun Block.Log.speakers() = lines.filterIsInstance<LogLine.Said>()

    private val marked = listOf(Span.Text("Dr. Vale"), Span.FootnoteRef(4))

    @Test
    fun `a speaker's name keeps its footnote number, before or after the colon`() {
        listOf(
            "<strong>Dr. Vale${mark(4)}:</strong>",
            "<strong>Dr. Vale${mark(4)} :</strong>",
            "<strong>Dr. Vale:${mark(4)}</strong>",
            "<strong>Dr. Vale${mark(4)}</strong>:",
            "<strong>Dr. Vale</strong>${mark(4)}:",
            "<strong>Dr. Vale:</strong>${mark(4)}",
        ).forEach { name ->
            val first = log(name).speakers().first()
            assertEquals(name, "Dr. Vale", first.speaker)
            assertEquals(name, marked, first.written)
            assertEquals(name, listOf(Span.Text("What did you hear?")), first.spans)
        }
    }

    @Test
    fun `a speaker's name keeps its link`() {
        val whole = log("""<strong><a href="/dr-vale">Dr. Vale</a>:</strong>""").speakers().first()
        assertEquals("Dr. Vale", whole.speaker)
        assertEquals(listOf(Span.Link("/dr-vale", listOf(Span.Text("Dr. Vale")))), whole.written)
        val part = log("""<strong>Dr. <a href="/dr-vale">Vale</a>:</strong>""").speakers().first()
        assertEquals(listOf(Span.Text("Dr. "), Span.Link("/dr-vale", listOf(Span.Text("Vale")))), part.written)
    }

    @Test
    fun `the space or line break between the parts of a name stays`() {
        fun link(word: String) = """<a href="/x">$word</a>"""
        fun linked(word: String) = Span.Link("/x", listOf(Span.Text(word)))
        listOf(
            "${link("Dr.")} ${link("Vale")}" to listOf(linked("Dr."), Span.Text(" "), linked("Vale")),
            "${link("Dr. Vale")} ${mark(4)}" to listOf(linked("Dr. Vale"), Span.Text(" "), Span.FootnoteRef(4)),
        ).forEach { (name, written) ->
            assertEquals(name, written, log("<strong>$name:</strong>").speakers().first().written)
        }
        val broken = listOf(Span.Text("Dr."), Span.LineBreak, linked("Vale"))
        assertEquals(broken, (broken + Span.Text(" :")).nameAsWritten())
        assertEquals(listOf(linked("Dr. Vale")), log("<strong>${link("Dr. Vale:")}</strong>").speakers().first().written)
    }

    @Test
    fun `a link without words leaves a plain name plain`() {
        assertEquals(emptyList<Span>(), log("""<strong><a href="/x"> </a>Dr. Vale:</strong>""").speakers().first().written)
    }

    @Test
    fun `a plain name is written once`() {
        assertTrue(log("<strong>Dr. Vale:</strong>").speakers().all { it.written.isEmpty() })
    }

    @Test
    fun `the begin and end lines keep their footnote numbers and links`() {
        val log = log(
            "<strong>Dr. Vale:</strong>",
            before = "<p><strong>&lt;Begin Log&gt;</strong>${mark(2)}</p>",
            after = """<p><strong><a href="/lamp">&lt;End Log&gt;</a></strong></p>""",
        )
        assertEquals(LogLine.Marker("<Begin Log>", listOf(Span.Text("<Begin Log>"), Span.FootnoteRef(2))), log.lines.first())
        assertEquals(LogLine.Marker("<End Log>", listOf(Span.Link("/lamp", listOf(Span.Text("<End Log>"))))), log.lines.last())
    }

    @Test
    fun `a field's label keeps its footnote number`() {
        val log = log(
            "<strong>Dr. Vale:</strong>",
            before = "<p><strong>Interviewer:</strong> Vale</p><p><strong>Foreword${mark(1)}:</strong> Held after the rain test.</p>",
        )
        val field = log.fields.last()
        assertEquals("Foreword", field.label)
        assertEquals(listOf(Span.Text("Foreword"), Span.FootnoteRef(1)), field.written)
    }

    @Test
    fun `a title with a footnote number or a link stays a line above the log`() {
        listOf("Interview Log 0000-2${mark(3)}", """<a href="/log-2">Interview Log 0000-2</a>""").forEach { title ->
            val blocks = parse(
                "<p><strong>$title</strong></p><p>[BEGIN LOG]</p><p><strong>Dr. Vale:</strong> Again.</p><p><strong>D-1001:</strong> No.</p>" +
                    "<p><strong>Dr. Vale:</strong> Why?</p><p><strong>D-1001:</strong> The lamp.</p><p>[END LOG]</p>",
            )
            assertEquals(title, listOf("Paragraph", "Log"), blocks.map { it::class.simpleName })
            assertEquals(null, (blocks[1] as Block.Log).title)
        }
    }
}
