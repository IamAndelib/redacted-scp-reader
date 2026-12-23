package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.FileLink
import app.redacted.reader.model.Span
import app.redacted.reader.parser.css.Styles
import app.redacted.reader.parser.css.readStyles
import org.junit.Assert.assertEquals
import org.junit.Test

/** The strip with arrows that many pages end with: it leads to the file before and after, as the usual line does. */
class LeadingOnTest {
    private val css = ".earthworm__arrowhead { position: absolute }"

    private fun side(place: String, href: String, name: String) = """<div class="$place" data-title="$name"><div class="inner earthworm__inner"><div class="image earthworm__arrowhead"></div>
           <div class="arrow earthworm__arrow"></div></div><p><a href="$href">$name</a></p></div>"""

    private fun strip(before: String, hub: String, after: String) = """<div class="earthworm {${'$'}class}">
        ${before.ifEmpty { side("first earthworm__previous", "/", "/") }}
        ${if (hub.isEmpty()) "" else """<div class="hub earthworm__hub"><p><a href="/$hub">$hub</a></p></div>"""}
        ${after.ifEmpty { side("last earthworm__next", "/", "/") }}</div>"""

    private val before = side("first earthworm__previous", "/scp-0099", "SCP-0099")
    private val after = side("last earthworm__next", "/scp-0101", "SCP-0101")

    private fun parse(strip: String): List<Block> = WikidotParser(styles = Styles(listOf(readStyles(css)))).parse("""<div id="page-content"><p>It hums.</p>$strip</div>""")

    private val hums = Block.Paragraph(listOf(Span.Text("It hums.")))

    @Test
    fun `it names the file before and the file after`() {
        val found = neighbours(parse(strip(before, "SCP-0100", after)), "SCP-0100")
        assertEquals(Neighbours(FileLink("scp-0099", "SCP-0099"), FileLink("scp-0101", "SCP-0101"), listOf(hums)), found)
    }

    @Test
    fun `a side that leads nowhere is left out, and a hub stays`() {
        val found = neighbours(parse(strip("", "lamp-hub", after)), "SCP-0100")
        assertEquals(null, found.previous)
        assertEquals(FileLink("scp-0101", "SCP-0101"), found.next)
        assertEquals(listOf(hums, Block.Paragraph(listOf(Span.Link("/lamp-hub", listOf(Span.Text("lamp-hub")))))), found.blocks)
    }

    @Test
    fun `a strip that says more than its links is read as it stands`() {
        val blocks = parse(strip(before, "", after).replace("</p></div></div>", "</p><p>Mind the lamp.</p></div></div>"))
        assertEquals(true, Block.Paragraph(listOf(Span.Text("Mind the lamp."))) in blocks)
        assertEquals(true, blocks.none { it is Block.Unsupported })
    }
}
