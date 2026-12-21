package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.LogLine
import app.redacted.reader.model.plainText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Interviews come out as logs: who said what. The structure is copied from real pages, the words are made up. */
class LogTest {
    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")

    private fun said(name: String, words: String) = "<p><strong>$name:</strong> $words</p>"

    private val exchange = listOf(
        said("Dr. Vale", "What did you hear?"),
        said("SCP-0000", "Nothing. That was the problem."),
        "<p><em>[SCP-0000 is silent for eleven seconds.]</em></p>",
        said("Dr. Vale", "And before that?"),
        said("SCP-0000", "Someone was counting."),
    ).joinToString("")

    @Test
    fun `an interview in a quote, with its fields and markers`() {
        val blocks = parse(
            "<blockquote>" + said("Interviewed", "SCP-0000") + said("Interviewer", "Dr. Vale") +
                said("Foreword", "Held after the rain test.") + "<p><strong>&lt;Begin Log&gt;</strong></p>" + exchange +
                "<p><strong>&lt;End Log&gt;</strong></p></blockquote>",
        )
        val log = blocks.single() as Block.Log
        assertEquals(listOf("Interviewed", "Interviewer", "Foreword"), log.fields.map { it.label })
        assertEquals("Held after the rain test.", log.fields[2].spans.plainText().trim())
        assertEquals("<Begin Log>", (log.lines.first() as LogLine.Marker).text)
        assertEquals("<End Log>", (log.lines.last() as LogLine.Marker).text)
        val first = log.lines[1] as LogLine.Said
        assertEquals("Dr. Vale", first.speaker)
        assertEquals("What did you hear?", first.spans.plainText().trim())
        assertTrue(log.lines[3] is LogLine.Action)
    }

    @Test
    fun `a speaker's name outside the bold, a title above, and a speaker going on`() {
        val blocks = parse(
            "<blockquote><p><strong>Interview Log 0000-2</strong></p>" +
                "<p><strong>Dr. Vale</strong>: Again.</p><p><strong>D-1001</strong>: No.</p><p>I said no twice.</p><p><em>D-1001 sits down.</em></p>" +
                "<p><strong>Dr. Vale</strong>: Why?</p><p><strong>D-1001</strong>: The lamp.</p></blockquote>",
        )
        val log = blocks.single() as Block.Log
        assertEquals("Interview Log 0000-2", log.title)
        assertEquals(listOf("Dr. Vale", "D-1001", "D-1001", null, "Dr. Vale", "D-1001"), log.lines.map { (it as? LogLine.Said)?.speaker })
        assertTrue((log.lines[2] as LogLine.Said).continued)
        // A line in italics without a name is what happens.
        assertTrue(log.lines[3] is LogLine.Action)
    }

    @Test
    fun `at the top of the page, a log needs its markers`() {
        val marked = parse("<p>The file goes on.</p><p>[BEGIN LOG]</p>$exchange<p>[END LOG]</p><p>Afterwards.</p>")
        assertEquals(listOf("paragraph", "log", "paragraph"), marked.map { it::class.simpleName!!.lowercase() })
        val bare = parse(exchange)
        assertTrue(bare.none { it is Block.Log })
    }

    @Test
    fun `labels that are fields, not people, are no conversation`() {
        val test = List(2) { said("Input", "A lamp.") + said("Setting", "Fine.") + said("Output", "A brighter lamp.") }.joinToString("")
        assertTrue(parse("<blockquote>$test</blockquote>").none { it is Block.Log })
    }

    @Test
    fun `one person speaking is no conversation`() {
        assertTrue(parse("<blockquote>${said("Dr. Vale", "One.")}${said("Dr. Vale", "Two.")}${said("SCP-0000", "Three.")}</blockquote>").none { it is Block.Log })
    }

    @Test
    fun `what stands around the log in its quote stays there`() {
        val blocks = parse("<blockquote><p>Recorded on a tape.</p>$exchange<p><strong>Closing Statement:</strong> Tape kept.</p></blockquote>")
        assertEquals(listOf("quote", "log", "quote"), blocks.map { it::class.simpleName!!.lowercase() })
    }
}
