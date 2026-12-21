package app.redacted.reader.parser

import app.redacted.reader.model.outline
import app.redacted.reader.model.LogField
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

    @Test
    fun `a file's own sections, in a quote, are no log`() {
        val sections = said("Item #", "SCP-0000") + said("Object Class", "Euclid") + said("Special Containment Procedures", "Kept dry.") +
            said("Description", "A lamp.") + said("Addendum", "None.")
        assertTrue(parse("<blockquote>$sections$sections</blockquote>").none { it is Block.Log })
    }

    @Test
    fun `the sections above a log stay sections, and only the conversation is the log`() {
        val blocks = parse(
            said("Item #", "SCP-0000") + said("Object Class", "Safe") + said("Special Containment Procedures", "Kept in a drawer.") +
                said("Description", "A brass bell.") + "<p>It rings once a year.</p>" + said("Addendum 0000-1", "Talk about its origin.") +
                "<p><strong>[BEGIN LOG]</strong></p>" + said("Dr. Vale", "Where was it?") + said("Agent Moss", "In a box.") +
                said("Dr. Vale", "Were there more?") + said("Agent Moss", "No.") + "<p><strong>[END LOG]</strong></p>",
        )
        val log = blocks.single { it is Block.Log } as Block.Log
        assertEquals(emptyList<LogField>(), log.fields)
        assertTrue(outline(blocks).map { it.title }.containsAll(listOf("Special Containment Procedures", "Description", "Addendum 0000-1")))
        // Item #, Object Class, the procedures, Description, its second paragraph and the addendum come first.
        assertEquals(6, blocks.indexOfFirst { it is Block.Log })
    }

    @Test
    fun `two records quoted one after the other are no log`() {
        val record = said("Item #", "SCP-0000") + said("Object Class", "Safe") + said("Special Containment Procedures", "Kept dry.") + said("Discovery", "Found in a field.")
        assertTrue(parse("<blockquote>$record$record</blockquote>").none { it is Block.Log })
    }

    @Test
    fun `a log right after another keeps the one before, and a marker is no title`() {
        fun bold(text: String) = "<p><strong>$text</strong></p>"
        val blocks = parse(
            bold("&lt;Begin Video Log, 0730&gt;") + said("Locale", "Hall four.") + said("Dr. Vale", "Morning.") + said("Agent Moss", "Late again.") +
                said("Dr. Vale", "Breakfast?") + said("Agent Moss", "Gone.") + bold("&lt;End Video Log, 0758&gt;") + bold("&lt;Begin Audio Log, 0930&gt;") + said("Caller", "Agent Moss") +
                said("Note", "Static all through.") + said("Agent Moss", "Come in.") + said("Base", "Go ahead.") + said("Agent Moss", "Smoke.") +
                said("Base", "Noted.") + bold("&lt;End Log, 0949&gt;"),
        )
        val logs = blocks.filterIsInstance<Block.Log>()
        assertTrue(logs.none { it.title?.contains("Begin") == true })
        val words = blocks.joinToString(" ") { if (it is Block.Log) it.plainText() else (it as? Block.Paragraph)?.spans?.plainText().orEmpty() }
        listOf("0730", "Hall four.", "Breakfast?", "0758", "0930", "Static all through.", "Smoke.", "0949").forEach { assertTrue(it, it in words) }
        assertTrue(logs.none { (it.lines.lastOrNull() as? LogLine.Marker)?.text?.contains("Begin") == true })
    }
}
