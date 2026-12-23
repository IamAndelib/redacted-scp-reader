package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The small pages that authors build themselves and set in a frame: read like the page, run, or left out. Made-up words. */
class FoundInFramesTest {
    private val address = "/scp-0000/html/63d4a27-42509"
    private val files = "https://scp-wiki.wdfiles.com/local--files/scp-0000"
    private val frame = """<iframe src="$address" class="html-block-iframe"></iframe>"""

    private fun said(value: String) = Block.Paragraph(listOf(Span.Text(value)))

    /** What a page shows whose frame holds [inside]. */
    private fun read(inside: String, page: String = "<p>It hums.</p>$frame"): List<Block> {
        val html = """<div id="page-content">$page</div>"""
        return WikidotParser().parse(withFound(html, mapOf(address to foundIn("<html>$inside</html>"))))
    }

    @Test
    fun `text and tables are read like the page`() {
        val html = """<head><title>Lamp</title><style>.off{display:none}</style></head><body><h2>Log</h2><p>It "hums" &amp; <b>glows</b>.</p><p class="off">x</p></body>"""
        val inside = listOf(
            Block.Heading(2, listOf(Span.Text("Log"))),
            Block.Paragraph(listOf(Span.Text("It \"hums\" & "), Span.Bold(listOf(Span.Text("glows"))), Span.Text("."))),
        )
        assertEquals(listOf(said("It hums."), Block.Framed(inside)), read(html))
    }

    @Test
    fun `one thing alone stands for its frame`() {
        assertEquals(listOf(said("It hums."), Block.Image("$files/lamp.png")), read("""<body><img src="$files/lamp.png"></body>"""))
        val tape = """<body><iframe src="https://www.youtube.com/embed/abcDEF12_-x"></iframe></body>"""
        assertEquals(Block.Video(Block.Video.YOUTUBE, "abcDEF12_-x"), read(tape).last())
    }

    @Test
    fun `a frame that shows nothing shows nothing here, and keeps its place among the rows`() {
        listOf("", "<head><style>hr{width:9px}</style></head><body> <br> </body>", "<body><p> </p><!-- a note --></body>").forEach {
            assertEquals(it, listOf(said("It hums."), Block.Framed(emptyList())), read(it))
        }
    }

    @Test
    fun `a program is run, not read`() {
        listOf(
            """<body><p id="count">9</p><script>setInterval(tick, 1000)</script></body>""",
            """<body><button onclick="tick()">Tick</button></body>""",
            """<body><canvas></canvas><script src="$files/lamp.js"></script></body>""",
        ).forEach { assertEquals(it, Block.Live(address), read(it).last()) }
    }

    @Test
    fun `a program that needs another server stays offered, as it can't run here`() {
        listOf(
            """<body><p>9</p><script src="https://code.example.com/tools.js"></script><script>tools.run()</script></body>""",
            """<body><script>go()</script><iframe src="https://games.example.org/"></iframe></body>""",
        ).forEach { assertEquals(it, address, (read(it).last() as Block.Unsupported).hint) }
    }

    @Test
    fun `a video on the wiki's own server plays, one from elsewhere stays offered`() {
        val own = """<body><video controls poster="$files/still.jpg"><source src="$files/tape.webm"><source src="$files/tape.mp4"></video></body>"""
        assertEquals(Block.Footage("$files/tape.mp4", "$files/still.jpg"), read(own).last())
        assertEquals(Block.Footage("$files/tape.mp4"), read(own.replace(Regex(" poster=\"[^\"]*\""), "").replace("https:", "http:")).last())
        assertTrue(read(own.replace("scp-wiki.wdfiles.com", "tapes.example.org")).last() is Block.Unsupported)
    }

    @Test
    fun `a sound beside words is a sound`() {
        val html = """<body><p>Press play.</p><audio controls><source src="$files/hum.mp3"></audio></body>"""
        assertEquals(Block.Framed(listOf(said("Press play."), Block.Sound("$files/hum.mp3", ""))), read(html).last())
    }

    @Test
    fun `a frame in the wiki's picture box keeps the caption`() {
        val box = """<div class="scp-image-block"><p>$frame</p><div class="scp-image-caption"><p>The lamp.</p></div></div>"""
        val picture = Block.Image("$files/lamp.png", listOf(Span.Text("The lamp.")))
        assertEquals(listOf(picture), read("""<body><img src="$files/lamp.png"></body>""", box))
        assertEquals(listOf(Block.Framed(listOf(Block.Live(address), said("The lamp.")))), read("<body><p>9</p><script>tick()</script></body>", box))
    }

    @Test
    fun `what was found stays with the page and isn't replaced`() {
        val html = """<div id="page-content">$frame</div>"""
        val found = foundIn("<body><p>It \"hums\" &amp; <i>glows</i> > all.</p></body>")
        val page = withFound(html, mapOf(address to found))
        assertEquals(mapOf(address to found), knownFrames(page))
        assertEquals(setOf(address), ownFrames(page))
        assertEquals(page, withFound(page, mapOf(address to "another")))
    }
}
