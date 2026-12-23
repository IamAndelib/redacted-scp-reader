package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.PictureCredit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.measureTime

/** The HTML copies the structure of the wiki's license boxes; names and words are made up. */
class PictureCreditsTest {
    private fun entry(file: String, more: String = "") = """<blockquote><p><strong>Filename:</strong> $file<br/>
        <strong>Name:</strong> a lamp at night.jpg<br/>
        <strong>Author:</strong> <span class="printuser"><a href="https://www.wikidot.com/user:info/ann"><img alt="Ann"/></a><a
          href="https://www.wikidot.com/user:info/ann">Ann Vale</a></span><br/>
        <strong>License:</strong> CC BY-SA 3.0<br/>
        <strong>Source Link:</strong> <a href="https://example.org/lamp">Archive</a>$more</p></blockquote>"""

    private fun read(pictures: String, box: String) = WikiPage().article(
        """<div id="page-content">$pictures<div class="licensebox"><div class="collapsible-block">$box</div></div></div>
           <div id="page-info"></div>""",
        "scp-0000",
    )!!

    private fun picture(src: String) = """<div class="scp-image-block"><img src="$src"></div>"""

    private fun credit(file: String) = PictureCredit(file, "Ann Vale", "CC BY-SA 3.0", "https://example.org/lamp")

    @Test
    fun `matches a picture with its license by file name`() {
        listOf(
            "https://wiki.wdfiles.com/local--files/scp-0000/Lamp%20One.JPG",
            "https://wiki.wdfiles.com/local--resized-images/scp-0000/lamp one.jpg/medium.jpg",
            "lamp one.jpg?v=2",
        ).forEach {
            assertEquals(it, credit("Lamp one.jpg"), (read(picture(it), entry("Lamp one.jpg")).blocks.single() as Block.Image).credit)
        }
    }

    @Test
    fun `small differences in writing don't matter`() = mapOf(
        "lamp-1.jpg" to "lamp-1",
        "lamp-1.png" to "Lamp-1.jpg",
        "old%20lamp%20%281%29.jpg" to "old%20lamp%20%281%29.jpg",
        "old_lamp_(1).jpg" to "File:Old lamp (1).jpg",
        "lamp.jpg" to "lamp.jpg\u200B",
    ).forEach { (src, written) ->
        assertEquals(src, "Ann Vale", (read(picture("https://x.org/$src"), entry(written)).blocks.single() as Block.Image).credit?.author)
    }

    @Test
    fun `one entry can be about several pictures`() {
        assertEquals(
            listOf("a.jpg", "b.png", "c.gif"),
            read("<p>a</p>", entry("a.jpg, b.png and c.gif")).pictureCredits.map {
                it.fileName
            },
        )
        val one = "Store, main street.jpg"
        assertEquals(listOf(one), read("<p>a</p>", entry(one)).pictureCredits.map { it.fileName })
    }

    @Test
    fun `a picture with almost the same name isn't the same`() = mapOf(
        "lamp-new.jpg" to "lamp.jpg",
        "lamp2.jpg" to "lamp.jpg",
        "lamp.jpg" to "N/A",
    ).forEach { (src, written) ->
        assertNull(src, (read(picture("https://x.org/$src"), entry(written)).blocks.single() as Block.Image).credit)
    }

    @Test
    fun `the exact name wins over the same name with another ending`() {
        val other = entry("lamp.png").replace("Ann Vale", "B. Stone")
        val image = read(picture("https://x.org/lamp.jpg"), entry("lamp.jpg") + other).blocks.single() as Block.Image
        assertEquals("Ann Vale", image.credit?.author)
    }

    @Test
    fun `matches a picture inside a fold`() {
        val fold = """<div class="collapsible-block"><div class="collapsible-block-content">${picture("a.jpg")}</div></div>"""
        val blocks = (read(fold, entry("a.jpg")).blocks.single() as Block.Collapsible).blocks
        assertEquals(credit("a.jpg"), (blocks.single() as Block.Image).credit)
    }

    @Test
    fun `a picture nobody mentions has none`() = assertNull((read(picture("b.jpg"), entry("a.jpg")).blocks.single() as Block.Image).credit)

    @Test
    fun `keeps credits that match no picture`() = assertEquals(listOf(credit("a.jpg"), credit("b.jpg")), read("<p>a</p>", entry("a.jpg") + entry("b.jpg")).pictureCredits)

    @Test
    fun `what a picture was made from doesn't replace what is said about itself`() {
        val origin = """<br/><strong>Derivative Of:</strong></p><blockquote><p><strong>Name:</strong> x.jpg<br/>
            <strong>Author:</strong> Someone Else<br/><strong>License:</strong> CC0</p></blockquote><p>"""
        assertEquals(listOf(credit("a.jpg")), read("<p>a</p>", entry("a.jpg", origin)).pictureCredits)
    }

    @Test
    fun `what the box leaves open stays open`() = assertEquals(
        listOf(PictureCredit("a.jpg", null, "CC0", null)),
        read(
            "<p>a</p>",
            "<blockquote><p><strong>Filename:</strong> a.jpg<br><strong>Author:</strong> <br><b>License</b>: CC0</p></blockquote>",
        ).pictureCredits,
    )

    @Test
    fun `a hostile license box with 5,000 entries is read quickly`() {
        val box = (1..5_000).joinToString("") { entry("$it.jpg") }
        read("<p>a</p>", entry("warm-up.jpg"))
        // The fastest of three: a busy machine can hold up one, slow code holds up all.
        val took = (1..3).minOf { measureTime { assertEquals(5_000, read("<p>a</p>", box).pictureCredits.size) } }
        assertTrue("$took", took.inWholeMilliseconds < 2_000)
    }

    @Test
    fun `a description is kept, a file name isn't one`() {
        fun described(alt: String) = (
            read(
                """<div class="scp-image-block"><img src="https://x.org/lamp.jpg" alt="$alt"></div>""",
                "",
            ).blocks.single() as Block.Image
            ).altText
        assertEquals("A lamp in a hallway", described("A lamp in a hallway"))
        listOf("lamp.jpg", "other-file.png", " ").forEach { assertNull(it, described(it)) }
    }
}
