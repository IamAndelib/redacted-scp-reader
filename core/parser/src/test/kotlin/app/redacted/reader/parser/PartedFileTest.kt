package app.redacted.reader.parser

import app.redacted.reader.model.ArticleFlag
import app.redacted.reader.model.Block
import app.redacted.reader.model.footnotes
import app.redacted.reader.model.plainText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The structures are those of files the wiki gives in several parts; the words are made up. */
class PartedFileTest {
    private fun page(content: String) = """<html><body><div id="page-title">SCP-0000</div><div id="page-content">$content</div>
        <div id="page-info">page revision: 1</div></body></html>"""

    private fun link(part: Int, words: String = "here") = """<p><a href="http://scp-wiki.wikidot.com/scp-0000/offset/$part">$words</a></p>"""

    private fun file(vararg pages: String): PartedFile = PartedFile.start(page(pages.first()), "scp-0000")!!.apply { pages.drop(1).forEach { add(page(it)) } }

    private fun PartedFile.text() = article().blocks.map { if (it is Block.Part) it else it.plainText() }

    @Test
    fun `a file without parts is as it was`() {
        val file = file("<p>It hums.</p>")
        assertNull(file.next)
        assertEquals(listOf("It hums."), file.text())
        assertEquals(emptySet<ArticleFlag>(), file.article().flags)
    }

    @Test
    fun `a page that leads on to the next is joined with it, until one leads no further`() {
        val file = file("<p>It hums.</p>${link(1)}")
        assertEquals(1, file.next)
        file.add(page("<p>It hums louder than before.</p>${link(2, "on")}"))
        assertEquals(2, file.next)
        file.add(page("<p>Then nobody heard anything.</p>${link(0, "back")}"))
        assertNull(file.next)
        assertEquals(
            listOf(
                "It hums.",
                "here",
                Block.Part(2, 3),
                "It hums louder than before.",
                "on",
                Block.Part(3, 3),
                "Then nobody heard anything.",
                "back",
            ),
            file.text(),
        )
    }

    @Test
    fun `a list of all parts is no choice`() {
        val menu = (0..2).joinToString("") { link(it, "Part $it") }
        val file = file("$menu<p>One lamp.</p>")
        assertEquals(1, file.next)
        file.add(page("$menu<p>Two moths circled the glass.</p>"))
        assertEquals(2, file.next)
        file.add(page("$menu<p>Three keepers left at dawn.</p>"))
        assertNull(file.next)
        assertEquals(1, file.text().count { it == "Part 1" })
    }

    @Test
    fun `a part from a list of all parts may repeat most of the others, and those after it still come`() {
        val menu = (0..3).joinToString("") { link(it, "Part $it") }
        val said = (1..60).joinToString(" ") { "lamp$it" }
        val file = file("$menu<p>$said</p>", "$menu<p>$said</p><p>Two moths circled the glass.</p>")
        assertEquals(2, file.next)
        file.add(page("$menu<p>Nobody lit it.</p>"))
        assertEquals("the same page in another look still isn't a part", 3, file.next)
        file.add(page("$menu<p>$said</p>"))
        assertNull(file.next)
        assertEquals(listOf(Block.Part(2, 4), Block.Part(3, 4)), file.article().blocks.filterIsInstance<Block.Part>())
    }

    @Test
    fun `a choice stays the reader's`() {
        assertNull(file("<p>Go left or right?</p>${link(1, "left")}${link(2, "right")}").next)
        assertNull(file("<p>A door further on.</p>${link(3, "open")}").next)
    }

    @Test
    fun `the same words in another look are not a part`() {
        val story = "<p>${"The lamp hums while the keeper sleeps. ".repeat(20)}</p>"
        val file = file("$story${link(1, "ACCESSIBILITY MODE")}", "$story<p>You are in accessibility mode</p>${link(2)}")
        assertNull(file.next)
        assertEquals(2, file.text().size)
        assertFalse(ArticleFlag.PARTIAL in file.article().flags)
    }

    @Test
    fun `a slightly reworded copy is not a part`() {
        val story = (1..40).joinToString("") { "<p>On night $it the keeper wrote that lamp $it hummed until the ${it}th moth came to rest on it.</p>" }
        assertNull(file("$story${link(1)}", "${story.replace("night 1", "evening 1")}${link(2)}").next)
    }

    @Test
    fun `only links to this file's own parts lead on`() {
        assertNull(file("""<p><a href="/scp-0001/offset/1">another file</a></p>""").next)
        assertNull(file("""<p><a href="https://example.com/scp-0000/offset/1">elsewhere</a></p>""").next)
        assertNull(file("""<div style="display: none">${link(1)}</div><p>It hums.</p>""").next)
        assertEquals(1, file("""<p><a href="https://www.scpwiki.com/SCP-0000/noredirect/true/offset/1">on</a></p>""").next)
    }

    @Test
    fun `what every part repeats is shown once, at the beginning or at the end`() {
        val head = "<p>Lamp files</p>"
        val foot = "<p>With thanks to Bo Reed.</p>"
        val file = file("$head<p>It hums.</p>${link(1)}$foot", "$head<p>It stopped at noon.</p>$foot")
        assertEquals(listOf("Lamp files", "It hums.", "here", Block.Part(2, 2), "It stopped at noon.", "With thanks to Bo Reed."), file.text())
    }

    @Test
    fun `footnotes are counted on, so each number has its own note`() {
        fun noted(words: String, note: String) = """<p>$words<sup class="footnoteref"><a id="footnoteref-1" href="javascript:;">1</a></sup></p>
            ${link(1)}<div class="footnotes-footer"><div class="title">Footnotes</div>
            <div class="footnote-footer" id="footnote-1"><a href="javascript:;">1</a>. $note</div></div>"""
        val article = file(noted("It hums", "Softly."), noted("It stopped at noon", "By the kitchen clock.")).article()
        assertEquals(listOf("Softly.", "By the kitchen clock."), footnotes(article.blocks).toSortedMap().values.map { it.spans.plainText() })
        assertTrue(article.blocks.toString(), "FootnoteRef(number=2)" in article.blocks.toString())
    }

    @Test
    fun `a part that didn't come is said where it belongs`() {
        val article = file("<p>It hums.</p>${link(1)}").article()
        assertEquals(Block.Part(2, 2, missing = true), article.blocks.last())
        assertEquals(setOf(ArticleFlag.PARTIAL), article.flags)
    }

    @Test
    fun `no more parts than any file has, whatever the pages say`() {
        val file = file("<p>Lamp 0</p>${link(1)}")
        while (file.next != null) file.add(page("<p>Lamp ${file.next} burns apart from every other one</p>${link(file.next!! + 1)}"))
        assertTrue("${file.text().size}", file.text().count { it is Block.Part } < 50)
    }

    @Test
    fun `a part with hardly a word, or only a picture, is a part`() {
        val file = file("<p>It hums.</p>${link(1)}", """<img src="https://scp-wiki.wdfiles.com/local--files/scp-0000/lamp.png">${link(2, "on")}""")
        assertEquals(2, file.next)
        file.add(page("<p>Gone.</p>"))
        assertEquals("Gone.", file.text().last())
    }
}
