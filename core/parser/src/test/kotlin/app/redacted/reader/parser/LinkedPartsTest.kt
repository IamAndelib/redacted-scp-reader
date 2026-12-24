package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.model.Tab
import app.redacted.reader.model.placeOf
import app.redacted.reader.model.plainText
import app.redacted.reader.parser.css.Styles
import app.redacted.reader.parser.css.readStyles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Text a page shows once a link on it is touched. The HTML copies the wiki's structure; the words are made up. */
class LinkedPartsTest {
    /** The empty marks the links lead to: without them a touch does nothing on the wiki either. */
    private val marks = listOf("target", "target-b", "target-c", "target-1", "target-2", "offset2").joinToString("") { """<div id="u-$it"></div>""" }

    private fun parse(html: String, css: String) = WikidotParser(styles = Styles(listOf(readStyles(css)))).parse("""<div id="page-content">$marks$html</div>""")

    private fun said(value: String, vararg marks: String) = Block.Paragraph(listOf(Span.Text(value, marks.toList())))

    private fun fold(label: String, vararg inside: Block) = Block.Collapsible(label, label, inside.toList())

    private val swaps = """
        .firstFile, .secondFile, .thirdFile { display: none; }
        :has(#u-target:target) .firstFile, :has(#u-target-b:target) .secondFile, :has(#u-target-c:target) .thirdFile { display: block; }
        :has(*:target) .generalFile { display: none; }
    """

    @Test
    fun `text behind a link opens as a fold in the link's place, one draft inside the other`() {
        val html = """<div class="generalFile"><p>The lamp is a lamp.</p><p><a href="#u-target">An earlier draft was kept.</a></p><p>End.</p></div>
            <div class="firstFile"><p>It hums.</p><p><a href="#u-target-b">One more draft.</a></p></div>
            <div class="secondFile"><p>It knows a name.</p></div>"""
        assertEquals(
            listOf(
                said("The lamp is a lamp."),
                fold("An earlier draft was kept.", said("It hums."), fold("One more draft.", said("It knows a name."))),
                said("End."),
            ),
            parse(html, swaps),
        )
    }

    @Test
    fun `a link in a sentence stays there, and its text opens under the sentence`() {
        val html = """<div id="u-default"><p>For the new page, press <a href="#u-offset2">HERE.</a></p></div>
            <div id="u-offset2-content"><p>It hums.</p></div>"""
        val css = """#u-offset2-content { display: none; } :has(#u-offset2:target) #u-default { display: none; }
            :has(#u-offset2:target) #u-offset2-content { display: block; }"""
        val (line, under) = parse(html, css)
        assertEquals("For the new page, press HERE.", (line as Block.Paragraph).spans.plainText())
        assertEquals(fold("HERE.", said("It hums.", "u-offset2")), under)
    }

    @Test
    fun `two links in one line open two folds under it, in their order`() {
        val html = """<div class="generalFile">See <a href="#u-target">one</a> or <a href="#u-target-b">two</a>.<p>End.</p></div>
            <div class="firstFile"><p>First.</p></div><div class="secondFile"><p>Second.</p></div>"""
        assertEquals(listOf(fold("one", said("First.", "u-target")), fold("two", said("Second.", "u-target-b")), said("End.")), parse(html, swaps).drop(1))
    }

    private val site = """
        .display { display: none; } :has(*:target) .start { display: none; } :has(*:target) .home { color: black; }
        :has(#u-target-1:target) .block-1, :has(#u-target-2:target) .block-2 { display: block; }
    """
    private val menu = """<div class="navigation"><p><a class="home" href="#">Front page</a> <a href="#u-target-1">About lamps</a>
        <a href="#u-target-2">What to do</a></p></div>"""

    @Test
    fun `a menu whose words each swap the page becomes tabs, the front page first`() {
        val html = """<p>Lamp Safety Office</p>$menu
            <div><div class="start"><p>A lit lamp is a safe lamp.</p></div>
            <div class="block-1 display"><p>It should not know your name.</p><p>See <a href="#u-target-2">What to do</a>.</p></div>
            <div class="block-2 display"><p>Leave the room.</p><p><a href="#u-target-2">Back to top</a></p></div></div><p>End.</p>"""
        val blocks = parse(html, site)
        assertEquals(said("Lamp Safety Office"), blocks.first())
        assertEquals(said("End."), blocks.last())
        val tabs = (blocks[1] as Block.Tabs).tabs
        assertEquals(listOf("Front page", "About lamps", "What to do"), tabs.map(Tab::title))
        assertEquals(listOf(said("A lit lamp is a safe lamp.")), tabs[0].blocks)
        assertEquals("the way back to its own start is the app's", listOf(said("Leave the room.", "u-target-2")), tabs[2].blocks)
        assertEquals(3, blocks.size)
        assertEquals("a link to another page of it leads to that tab", listOf(1, 2), blocks.placeOf("u-target-2"))
    }

    @Test
    fun `without a front page to go back to, a menu's words are folds`() {
        val html = """<p><a href="#u-target-1">About lamps</a> <a href="#u-target-2">What to do</a></p>
            <div class="block-1 display"><p>One.</p></div><div class="block-2 display"><p>Two.</p></div>"""
        assertEquals(listOf(fold("About lamps", said("One.")), fold("What to do", said("Two."))), parse(html, site))
    }

    @Test
    fun `what no link on the page shows is still offered from the original`() {
        val css = "$swaps .hint { display: none; } p:hover .hint { display: inline; }"
        val orphan = """<p>It hums.</p><div class="firstFile"><p>Nobody can get here from the page.</p></div>"""
        assertTrue(parse(orphan, css).last() is Block.Unsupported)
        val own = """<div class="firstFile"><p>Only a <a href="#u-target">link</a> of its own.</p></div>"""
        assertTrue(parse(own, css).single() is Block.Unsupported)
        val ring = """<div class="firstFile"><p><a href="#u-target-b">b</a></p></div><div class="secondFile"><p><a href="#u-target">a</a></p></div>"""
        assertTrue(parse(ring, css).isNotEmpty())
    }

    @Test
    fun `a line that also holds a picture or another link stays`() {
        val picture = """<img src="https://scp-wiki.wdfiles.com/local--files/scp-0000/lamp.png">"""
        val behind = """<div class="firstFile"><p>First.</p></div>"""
        val beside = parse("""<div class="generalFile"><p><a href="#u-target">one</a> <a href="/scp-0001">→</a></p><p>End.</p></div>$behind""", swaps)
        assertTrue(beside.toString(), "scp-0001" in beside.toString())
        val pictured = parse("""<div class="generalFile"><p>$picture<a href="#u-target">one</a></p><p>End.</p></div>$behind""", swaps)
        assertTrue(pictured.toString(), "lamp.png" in pictured.toString())
    }

    @Test
    fun `a link in a hidden box doesn't take the text away from the one that shows`() {
        val html = """<div class="gone"><p><a href="#u-target">one</a></p></div>
            <div class="generalFile"><p>See <a href="#u-target">one</a>.</p></div><div class="firstFile"><p>First.</p></div>"""
        assertTrue(fold("one", said("First.", "u-target")) in parse(html, "$swaps .gone { display: none }"))
    }

    @Test
    fun `a menu is found also when the page links to its parts before it`() {
        val html = """<div class="generalFile"><p>See <a href="#u-target">the lamp</a> or <a href="#u-target-b">the moth</a>.</p></div>
            <div class="menu"><a href="#">Front</a> <a href="#u-target">Lamp</a> <a href="#u-target-b">Moth</a></div>
            <div class="firstFile"><p>First.</p></div><div class="secondFile"><p>Second.</p></div>"""
        val tabs = parse(html, swaps).filterIsInstance<Block.Tabs>().single()
        assertEquals(listOf("Front", "Lamp", "Moth"), tabs.tabs.map { it.title })
    }
}
