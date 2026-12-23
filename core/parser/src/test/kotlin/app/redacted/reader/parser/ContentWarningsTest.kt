package app.redacted.reader.parser

import app.redacted.reader.model.Article
import app.redacted.reader.model.ArticleFlag
import app.redacted.reader.model.plainText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The structures are the wiki's warning boxes; the words of the pages are made up. */
class ContentWarningsTest {
    private fun read(content: String): Article = WikiPage().article(
        """<html><body><div id="page-title">SCP-0000</div><div id="page-content">$content</div>
            <div id="page-info">page revision: 1</div></body></html>""",
        "scp-0000",
    )!!

    /** The wiki's box: every kind it knows, of which the page switches some on. */
    private val adultBox = """
        <ul class="modal-wrapper"><li class="unfolded"><div id="u-adult-warning">
          <div id="u-adult-header"><p>ADULT CONTENT</p></div>
          <div id="u-adult-warning-content"><p>For adults only.</p>
            <div class="content-descriptor"><span style="display: syntax error near `{${'$'}sexual-r`">Sexual References: Of lamps.</span><br/>
              <span style="display: block">Gore: Of broken lamps.</span><br/>
              <span style="display: none">Suicide: Of no lamp.</span><br/>
              <span style="display: block">Torture: Of a lamp left on.</span><br/>
              <span style="display: block">Moths: they circle, and fall.</span><br/>
              <span style="display: syntax error near `{${'$'}custom} `">{${'$'}custom-content}</span></div>
            <div class="foldable-list-container choice"><a href="javascript:;">Continue</a></div></div>
        </div><br/></li></ul>"""

    private fun window(words: String) = """
        <ul class="creditRate"><li class="rateBox folded"><div id="u-credit-view">
          <div class="fader foldable-list-container"><a href="javascript:;">close</a></div>
          <div class="modalcontainer"><div class="modalbox">
            <div style="text-align: center;"><h2><span>Info</span></h2></div><hr/>
            <div class="credit first">$words</div><hr/></div></div></div></li></ul>
        <div class="content-warning creditRate">⚠️ content warning <span class="content-warning-arrow"> </span></div>
        <p>The lamp hums.</p>"""

    @Test
    fun `a file that only covers its pictures is flagged for it`() {
        val covered = """<div class="image-blur-reveal scp-image-block block-right"><div class="image-blur-reveal-image">
            <img src="https://scp-wiki.wdfiles.com/lamp.jpg" class="image"/></div></div>"""
        assertEquals(setOf(ArticleFlag.OBSCURES), read("$covered<p>It hums.</p>").flags)
        assertEquals(emptySet<ArticleFlag>(), read("""<img src="https://scp-wiki.wdfiles.com/lamp.jpg"/><p>It hums.</p>""").flags)
    }

    @Test
    fun `the adult box gives only the warnings its page switched on`() {
        val article = read("$adultBox<p>It hums.</p>")
        // The wiki explains its own kinds the same way on every page; an author's own words stay whole.
        assertEquals(listOf("Gore", "Torture", "Moths: they circle, and fall."), article.contentWarnings)
        assertEquals(setOf(ArticleFlag.ADULT), article.flags)
    }

    @Test
    fun `the adult box is not part of the text`() {
        assertEquals("It hums.", read("$adultBox<p>It hums.</p>").blocks.plainText())
    }

    @Test
    fun `an adult box without a warning switched on still says that the file is for adults`() {
        val article = read(adultBox.replace("display: block", "display: none"))
        assertEquals(emptyList<String>(), article.contentWarnings)
        assertEquals(setOf(ArticleFlag.ADULT), article.flags)
    }

    @Test
    fun `the window behind the warning button says what it warns about`() {
        fun warned(words: String) = read(window(words)).run { contentWarnings to flags }
        val moths = listOf("Moths.") to emptySet<ArticleFlag>()
        assertEquals(moths, warned("<p>⚠️ <strong>Content warning:</strong> This article contains <strong>moths</strong>.</p>"))
        assertEquals(moths, warned("<h2>Trigger Warnings</h2><p>This article contains moths.</p><p>By Ann Vale.</p>"))
        assertEquals(moths, warned("<p><strong>Author:</strong> Ann Vale<br/>CW: This article contains moths.<br/>More of my work</p>"))
        // Without a label, the line that says what is in it.
        assertEquals(moths, warned("<p><strong>Author:</strong> Ann Vale</p><p>This article contains moths.</p>"))
    }

    @Test
    fun `the summary's line starts with what the warning is about`() {
        fun kinds(words: String) = read(window("<p>Content warning:</p><p>$words</p>")).contentWarnings
        assertEquals(listOf("Moths."), kinds("- moths."))
        assertEquals(listOf("This article depicts moths and contains lamps."), kinds("This article depicts moths and contains lamps."))
    }

    @Test
    fun `a list after the label is the warning`() {
        assertEquals(
            listOf("Moths", "Broken glass"),
            read(window("<p>Content warning:</p><ul><li>Moths</li><li>Broken glass</li></ul><p>By Ann Vale.</p>")).contentWarnings,
        )
    }

    @Test
    fun `a warning the summary has no words for is still announced`() {
        val silent = read(window("<p><strong>Author:</strong> Ann Vale</p>"))
        assertEquals(emptyList<String>(), silent.contentWarnings)
        assertEquals(setOf(ArticleFlag.WARNED), silent.flags)
        val long = read(window("<p>Content warning: ${"moths and lamps, ".repeat(30)}</p>"))
        assertEquals(emptyList<String>(), long.contentWarnings)
        assertEquals(setOf(ArticleFlag.WARNED), long.flags)
    }

    @Test
    fun `a warning at the top of the text counts and stays in it`() {
        val article = read("<div style=\"border: solid 1px\"><h1>CONTENT WARNING</h1><p>Moths, all of them hungry.</p></div><p>It hums.</p>")
        assertEquals(listOf("Moths, all of them hungry."), article.contentWarnings)
        assertTrue("hungry" in article.blocks.plainText())
    }

    @Test
    fun `a fold called content warning counts by what is in it`() {
        val fold = """<div class="collapsible-block"><div class="collapsible-block-folded"><a class="collapsible-block-link">+ Content Warning; read first</a></div>
            <div class="collapsible-block-unfolded" style="display:none"><div class="collapsible-block-unfolded-link"><a class="collapsible-block-link">- Close</a></div>
            <div class="collapsible-block-content"><p>Moths circle here.</p></div></div></div><p>It hums.</p>"""
        assertEquals(listOf("Moths circle here."), read(fold).contentWarnings)
    }

    @Test
    fun `words about a warning inside the story are not one`() {
        val none = emptyList<String>() to emptySet<ArticleFlag>()
        fun warned(html: String) = read(html).run { contentWarnings to flags }
        assertEquals(none, warned("<p>The content warning was painted over.</p>"))
        assertEquals(none, warned("<p>${"The lamp hums. ".repeat(200)}</p><p>Content warning: moths.</p>"))
        assertFalse(ArticleFlag.WARNED in read("<p>This article contains moths.</p>").flags)
    }

    @Test
    fun `the arrow that points up at the box takes its words from there`() {
        val html = """<div class="info-container"><div class="collapsible-block">
            <div class="collapsible-block-folded"><a class="collapsible-block-link">More by this author</a></div>
            <div class="collapsible-block-unfolded"><div class="collapsible-block-content"><p>Content Warning: Moths.</p></div></div></div></div>
            <p>⚠️ content warning ↑</p><p>The lamp hums.</p>"""
        assertEquals(listOf("Moths."), read(html).contentWarnings)
    }
}
