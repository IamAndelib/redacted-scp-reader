package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Credit
import app.redacted.reader.model.Footnote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The structures are the wiki's credit boxes; the names and words are made up. */
class CreditBoxTest {
    private fun user(name: String) = """<span class="printuser avatarhover"><a href="https://www.wikidot.com/user:info/${name.lowercase()}"><img alt="$name" class="small" src="https://www.wikidot.com/avatar.php?userid=1&amp;size=small"/></a><a href="https://www.wikidot.com/user:info/${name.lowercase()}">$name</a></span>"""

    private fun creditView(credit: String) = """
        <div id="u-credit-view">
          <div class="fader foldable-list-container"><a href="javascript:;">close</a></div>
          <div class="modalcontainer"><div class="modalbox">
            <div style="text-align: center;"><h2><span>Info</span></h2></div>
            <hr/>
            <div class="close-credits foldable-list-container"><a href="javascript:;">X</a></div>
            $credit
            <hr/>
          </div></div>
        </div>"""

    private val creditRate = """
        <ul class="creditRate"><li class="rateBox folded">
          <div class="rate-box-with-credit-button"><div class="creditButton foldable-list-container"><p><a href="javascript:;"></a></p></div></div>
          ${creditView(
        """<div class="credit first"><p><strong>Author:</strong> ${user("Ann Vale")}<br/>Written for a contest about lamps.</p></div>
            <div class="credit"><p><strong>Images:</strong> The lamp photo is licensed under CC BY-SA 4.0.</p>
            <table class="rate_t3"><tr><td>91% (+40)</td></tr></table></div>""",
    )}
        </li></ul>"""

    private val warningButton = """<div class="content-warning creditRate">⚠️ Content Warning <span class="content-warning-arrow"> </span></div>"""

    private val authorLink = """
        <div class="authorlink-wrapper"><a href="javascript:;">Ann Vale</a>
          <div class="authorbox"><div class="authorcontent"><p>Written by ${user("Ann Vale")}<br/>More of their work is on <a href="/ann-vale-author-page">their page.</a></p></div></div>
        </div>"""

    private val infoBox = """
        <div class="info-container"><div class="collapsible-block">
          <div class="collapsible-block-folded"><a class="collapsible-block-link" href="javascript:;">+ More by this author</a></div>
          <div class="collapsible-block-unfolded" style="display:none">
            <div class="collapsible-block-unfolded-link"><a class="collapsible-block-link" href="javascript:;">- Less</a></div>
            <div class="collapsible-block-content"><p>Thanks to Bo Reed for reading it first.</p></div>
          </div>
        </div></div>"""

    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content"><p>It hums.</p>$html</div>""")

    private fun about(blocks: List<Block>) = blocks.last().let {
        assertTrue("ends with a fold, not $it", it is Block.Collapsible)
        it as Block.Collapsible
        assertEquals("+ Author’s addendum", it.showLabel)
        assertEquals("- Author’s addendum", it.hideLabel)
        it.blocks
    }

    private fun List<Block>.words() = joinToString(" ") { it.text() }

    @Test
    fun `the credit window becomes the end of the file, without its buttons and votes`() {
        val blocks = parse(creditRate)
        assertEquals(2, blocks.size)
        val words = about(blocks).words()
        listOf("Author:", "Ann Vale", "Written for a contest about lamps.", "Images:", "licensed under CC BY-SA 4.0").forEach { assertTrue(it, it in words) }
        listOf("close", "Info", "X", "91%", "Content Warning").forEach { assertFalse(it, Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(words)) }
        assertTrue(about(blocks).none { it.hasUnsupported() })
    }

    @Test
    fun `behind a content warning button, the window comes first, named as the button is`() {
        val blocks = parse(warningButton + creditRate + "<p>The story.</p>")
        val fold = blocks.first() as Block.Collapsible
        assertEquals("+ ⚠️ Content Warning", fold.showLabel)
        assertTrue("Written for a contest about lamps." in fold.blocks.words())
        assertEquals(listOf("It hums.", "The story."), blocks.drop(1).map { it.text() })
    }

    @Test
    fun `the author box keeps its words but not its button`() {
        val words = about(parse(authorLink)).words()
        assertTrue("Written by Ann Vale" in words)
        assertTrue("their page." in words)
        assertEquals(1, Regex("Ann Vale").findAll(words).count())
    }

    @Test
    fun `the info box stays where it is, as the fold it is on the wiki`() {
        // Some hold warnings for what follows, some are part of the story.
        val blocks = parse(infoBox + "<p>The end.</p>")
        val fold = blocks[1] as Block.Collapsible
        assertEquals("+ More by this author", fold.showLabel)
        assertTrue("Thanks to Bo Reed" in fold.blocks.words())
        assertEquals(3, blocks.size)
    }

    @Test
    fun `all boxes go into one fold, after the footnotes`() {
        val footer = """<div class="footnotes-footer"><div class="title">Footnotes</div><div class="footnote-footer" id="footnote-1"><a href="javascript:;">1</a>. Once.</div></div>"""
        val blocks = parse(authorLink + infoBox + footer + creditRate)
        assertEquals(Block.Footnotes(listOf(Footnote(1, listOf(app.redacted.reader.model.Span.Text("Once."))))), blocks[blocks.size - 2])
        // In the order of the page.
        val words = about(blocks).words()
        assertTrue(words.indexOf("Written by") in 0..<words.indexOf("Author:"))
        assertFalse("Thanks to" in words)
    }

    @Test
    fun `a credit window that names nobody still keeps its words`() {
        val words = about(parse(creditView("""<div class="credit first"><p>Written long ago.</p></div>"""))).words()
        assertTrue("Written long ago." in words)
    }

    @Test
    fun `no words are lost`() {
        val html = """<div id="page-content">$warningButton<p>It hums.</p>$authorLink$infoBox$creditRate</div>"""
        assertEquals(emptyList<String>(), lostWords(html, WikidotParser().parse(html)))
    }

    @Test
    fun `names in the boxes are the authors when the license box names nobody`() {
        fun page(box: String, license: String) = """<html><body><div id="page-title">SCP-0000</div>
            <div id="page-content"><p>It hums.</p>$box$license</div><div id="page-info">page revision: 1</div></body></html>"""
        val nameless = WikiPage().article(page(creditRate, ""), "scp-0000")!!
        assertEquals(listOf(Credit("Ann Vale")), nameless.credits)
        val authored = WikiPage().article(page(authorLink, licenseBox("Cy Moss")), "scp-0000")!!
        assertEquals(listOf("Cy Moss"), authored.credits.map { it.name })
    }

    @Test
    fun `other words in a box marked as the credits stay where they are`() {
        val blocks = parse("""<div class="readtime creditRate"><p><span style="font-size:80%;">About ten minutes to read</span></p></div>""")
        assertEquals("About ten minutes to read", blocks.last().text().trim())
    }

    @Test
    fun `what the author box's wrapper holds besides the box stays where it is`() {
        val wrapped = authorLink.replace(
            "</div>\n        </div>",
            "</div>\n          <div class=\"blockquote\"><p>Contents: the lamp, the wick.</p></div></div>",
        )
        val blocks = parse(wrapped)
        assertEquals(listOf("It hums.", "Contents: the lamp, the wick."), blocks.dropLast(1).map { it.text().trim() })
        assertTrue(about(blocks).words(), "Written by" in about(blocks).words())
    }

    @Test
    fun `only the author box's button is left out of its wrapper`() {
        val wrapped = authorLink.replace(
            "</div>\n        </div>",
            "</div>\n          <a href=\"/lamp-works\">Other lamp works</a></div>",
        )
        assertTrue(parse(wrapped).dropLast(1).joinToString { it.text() }.contains("Other lamp works"))
    }

    @Test
    fun `a warning that only points up at the box opens at the top, without its arrow`() {
        val blocks = parse("""$authorLink<div style="text-align: right"><p>⚠️ content warning ↑</p></div><p>It glows.</p>""")
        val fold = blocks.first() as Block.Collapsible
        assertEquals("+ ⚠️ content warning", fold.showLabel)
        assertTrue(fold.blocks.toString(), "Written by" in fold.blocks.toString())
        assertEquals(1, blocks.count { it is Block.Collapsible })
        assertTrue(blocks.toString(), "↑" !in blocks.toString())
    }

    @Test
    fun `an arrow in a sentence stays`() {
        assertTrue("↑" in parse("<p>The content warning ↑ above was added by the lamp.</p>").toString())
    }
}
