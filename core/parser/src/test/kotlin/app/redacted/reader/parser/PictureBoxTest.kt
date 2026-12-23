package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.model.plainText
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pictures in the many boxes and links that pages put them in. Made-up words. */
class PictureBoxTest {
    private val files = "https://scp-wiki.wdfiles.com/local--files/scp-0000"

    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")

    private fun img(name: String = "lamp.jpg") = """<img src="$files/$name" alt="$name" class="image"/>"""

    @Test
    fun `a picture that fills the screen at a touch is that picture once`() {
        val html = """<div class="image-click-fullscreen scp-image-block block-center" style="max-width:700px;" data-feature="image-feature">
            <div class="image-click-fullscreen-base">${img()}</div><div class="image-click-fullscreen-image">${img()}</div>
            <div class="scp-image-caption show">The lamp.</div><div class="mobile-exit">✖</div></div>"""
        assertEquals(listOf(Block.Image("$files/lamp.jpg", listOf(Span.Text("The lamp.")))), parse(html))
    }

    @Test
    fun `a picture with two captions keeps both`() {
        val html = """<div class="scp-image-block"><a href="$files/lamp.jpg">${img()}</a><div class="scp-image-caption"><p>The lamp.</p></div>
            <div class="scp-image-caption"><p>[select it to enlarge]</p></div></div>"""
        val caption = listOf(Span.Text("The lamp."), Span.LineBreak, Span.Text("[select it to enlarge]"))
        assertEquals(listOf(Block.Image("$files/lamp.jpg", caption)), parse(html))
    }

    @Test
    fun `the face beside a name in the caption isn't a picture of the file`() {
        val name = """<span class="printuser avatarhover"><a href="https://example.org/u"><img class="small" src="https://example.org/face.png" alt="Dr. Made Up"/></a>
            <a href="https://example.org/u">Dr. Made Up</a></span>"""
        val picture = parse("""<div class="scp-image-block">${img()}<div class="scp-image-caption"><p>Drawn by $name</p></div></div>""").single()
        assertEquals(true, picture is Block.Image && picture.src == "$files/lamp.jpg")
        assertEquals("Drawn by Dr. Made Up", (picture as Block.Image).caption.plainText())
    }

    @Test
    fun `several pictures in one box are each shown, the caption under the last, a picture for a caption after it`() {
        val two = """<a href="$files/lamp.jpg">${img()}</a><br/><a href="$files/shed.jpg">${img("shed.jpg")}</a>"""
        val words = """<div class="scp-image-caption"><p>The lamp.</p></div>"""
        val shed = Block.Image("$files/shed.jpg")
        assertEquals(listOf(lamp, shed.copy(caption = caption)), parse("""<div class="scp-image-block">$two$words</div>"""))
        assertEquals(listOf(lamp, shed), parse("""<div class="scp-image-block">${img()}<div class="scp-image-caption">${img("shed.jpg")}</div></div>"""))
    }

    @Test
    fun `several pictures stay withheld when one leads to another page or words would be lost`() {
        listOf("""<a href="/scp-0001">${img("shed.jpg")}</a>""", """${img("shed.jpg")}<p>Loose words.</p>""").forEach { more ->
            assertEquals(more, true, parse("""<div class="scp-image-block">${img()}$more</div>""").single() is Block.Unsupported)
        }
    }

    @Test
    fun `a picture linked to its own file is that picture`() {
        listOf("$files/lamp.jpg", "$files/lamp", "https://example.org/large/lamp.PNG?v=2", "", "javascript:;", "#").forEach { address ->
            assertEquals(address, listOf(Block.Image("$files/lamp.jpg")), parse("""<a href="$address" target="_blank">${img()}</a>"""))
        }
    }

    @Test
    fun `a picture that leads to another page stays offered, so its link isn't lost`() {
        listOf("/scp-0001", "https://example.org/lamp", "#note").forEach { address ->
            assertEquals(address, true, parse("""<a href="$address">${img()}</a>""").single() is Block.Unsupported)
        }
    }

    private fun box(kind: String, inside: String, caption: String = """<div class="scp-image-caption show">The lamp.</div>""") = """<div class="$kind scp-image-block block-right" style="max-width:300px;" data-feature="image-feature">
            <div class="$kind-image" style="max-width:300px;">$inside</div>$caption</div>"""

    private val lamp = Block.Image("$files/lamp.jpg")
    private val caption = listOf(Span.Text("The lamp."))

    @Test
    fun `a picture the page covers until a touch is one picture, and known as covered`() {
        val cover = """<div class="image-block-slide-reveal-top"></div><div class="image-block-slide-reveal-bottom">${img()}</div>"""
        val noise = """${img()}<iframe src="/scp-0000/html/1-2" class="image html-block-iframe"></iframe>"""
        val covered = listOf(lamp.copy(caption = caption, obscured = true))
        assertEquals("blurred", covered, parse(box("image-blur-reveal", img())))
        assertEquals("behind a plain cover", covered, parse(box("image-block-slide-reveal", cover)))
        assertEquals("under noise", covered, parse(box("image-hover-noise-reveal", noise)))
    }

    @Test
    fun `a picture that turns into another is both, the shown one first`() {
        val both = """<a href="$files/lamp.jpg">${img()}</a><br/>${img("shed.jpg")}"""
        val compare = listOf(Block.Compare(lamp, Block.Image("$files/shed.jpg"), caption))
        assertEquals(compare, parse(box("image-change", both)))
        assertEquals(compare, parse(box("image-slide-revealer", both)))
    }

    @Test
    fun `the upper one can be in a frame of the author's own`() {
        fun page(frame: String) = box("image-slide-revealer", """<iframe $frame src="/scp-0000/html/1-2"></iframe><br/>${img("shed.jpg")}""")
        val found = "data-found=\"page:&lt;img src=&quot;$files/lamp.jpg&quot;&gt;\""
        assertEquals(listOf(Block.Compare(lamp, Block.Image("$files/shed.jpg"), caption)), parse(page(found)))
        assertEquals("not looked into yet", true, parse(page("")).single() is Block.Unsupported)
    }

    private fun carousel(images: String, caption: String = "<p>The lamp.</p>") = """<div class="carousel-container right">
        <iframe src="https://scp-wiki.wikidot.com/local--code/component%3Acarousel/1#?images=$images&amp;links={${'$'}links}&amp;wiki=scp-wiki&amp;page=SCP-0000&amp;interval=3"></iframe>
        <div class="carousel-caption-wrapper"><div class="carousel-caption false">$caption</div></div></div>"""

    @Test
    fun `pictures that take turns are a row, wherever they are kept`() {
        val shed = "https://pictures.example.org/shed%20two.jpg"
        val row = Block.PictureRow(listOf(lamp, Block.Image("$files/no%20lamp.png"), Block.Image(shed)), caption)
        assertEquals(listOf(row), parse(carousel("lamp.jpg,no%20lamp.png,$shed")))
        assertEquals("a name that was never filled in", listOf(row.copy(caption = emptyList())), parse(carousel("lamp.jpg,no%20lamp.png,$shed", "<p>{${'$'}caption}</p>")))
        assertEquals("only one", listOf(lamp.copy(caption = caption)), parse(carousel("lamp.jpg")))
    }

    @Test
    fun `a row whose pictures lead somewhere stays offered, so the links aren't lost`() {
        val linked = carousel("lamp.jpg,shed.jpg").replace("{${'$'}links}", "/scp-0001,/scp-0002")
        assertEquals(true, parse(linked).first() is Block.Unsupported)
    }

    @Test
    fun `a row's names may be encoded, and one of no known place stays offered`() {
        val row = Block.PictureRow(listOf(lamp, Block.Image("https://pictures.example.org/shed.jpg")), caption)
        assertEquals(listOf(row), parse(carousel("lamp.jpg%2Chttps%3A%2F%2Fpictures.example.org%2Fshed.jpg")))
        val placeless = carousel("lamp.jpg,shed.jpg").replace("page=SCP-0000", "page={${'$'}page}")
        assertEquals(true, parse(placeless).first() is Block.Unsupported)
    }

    @Test
    fun `a picture or a frame beside a set isn't lost`() {
        val row = carousel("lamp.jpg,shed.jpg").replace("<div class=\"carousel-caption-wrapper\">", img("moth.jpg") + "<div class=\"carousel-caption-wrapper\">")
        assertEquals(true, parse(row).single() is Block.Unsupported)
        val framed = box("image-change", img("lamp.jpg") + img("shed.jpg") + "<iframe src=\"/scp-0000/html/1-2\"></iframe>")
        assertEquals(true, parse(framed).single() is Block.Unsupported)
    }

    @Test
    fun `the wiki's slider holds both pictures in its frame, and the one beside it only makes room`() {
        val slider = """<html><head><script src="https://code.example.org/lib.js"></script></head><body><div class="revealer" id="sliderImageParent">
            <div role="img" class="img" id="top-img" alt="A lamp."></div><div role="img" class="img" id="btm-img" alt="A lamp, lit."></div>
            <input type="range" class="slider" id="slider"></div><script>const inputLeftURL = "$files/lamp.jpg";
            const inputRightURL = "$files/lit.jpg";</script></body></html>"""
        fun page(beside: String) = withFound(box("image-slide-revealer", """<iframe src="/scp-0000/html/1-2" class="html-block-iframe"></iframe><br/>${img(beside)}"""), mapOf("/scp-0000/html/1-2" to foundIn(slider)))
        val both = Block.Compare(Block.Image("$files/lamp.jpg", altText = "A lamp."), Block.Image("$files/lit.jpg", altText = "A lamp, lit."), caption)
        assertEquals(listOf(both), parse(page("lamp.jpg")))
        assertEquals("another picture beside it isn't lost", true, parse(page("moth.jpg")).single() is Block.Unsupported)
        val unnamed = slider.replace("$files/lit.jpg", "lit.jpg")
        assertEquals("a picture of no known place", "", foundIn(unnamed))
    }
}
