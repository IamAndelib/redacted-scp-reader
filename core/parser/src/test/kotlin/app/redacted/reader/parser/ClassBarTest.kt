package app.redacted.reader.parser

import app.redacted.reader.model.Acs
import app.redacted.reader.model.Block
import app.redacted.reader.model.ClassLabel
import app.redacted.reader.model.DisruptionClass
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.RiskClass
import app.redacted.reader.parser.css.Styles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The structure is the wiki's class bar; the words are the system's own names. */
class ClassBarTest {
    private fun bar(names: String, contain: String, second: String, disrupt: String, risk: String) = """
        <div class="anom-bar-container item-0000 $names">
          <div class="anom-bar">
            <div class="top-box">
              <div class="top-left-box"><span class="item">Item#:</span> <span class="number">0000</span></div>
              <div class="top-right-box"><div class="level">Level 3</div></div>
            </div>
            <div class="bottom-box">
              <div class="text-part">
                <div class="main-class">
                  <div class="contain-class"><div class="class-category">Containment Class:</div><div class="class-text">$contain</div></div>
                  <div class="second-class"><div class="class-category">Secondary Class:</div><div class="class-text">$second</div></div>
                </div>
                <div class="disrupt-class"><div class="class-category">Disruption Class:</div><div class="class-text">$disrupt</div></div>
                <div class="risk-class"><div class="class-category">Risk Class:</div><div class="class-text">$risk</div></div>
              </div>
              <div class="diamond-part"><div class="danger-diamond"><a href="/classification-committee-memo">More Info</a></div></div>
            </div>
          </div>
        </div>"""

    private fun read(html: String) = classBar(readHtml(html).body().child(0))

    private fun scale(name: String, level: String) = """
        <div class="scale EN-base $name"><div class="class1"><div class="level-text"><span class="base false EN">$level/0000</span>LEVEL<span class="base false EN">$level/0000</span></div>
          <div class="class-text">CLASSIFIED</div></div>
          <div class="item1 EN"><div class="itemnum EN">Item #: SCP-0000</div><div class="objclass EN"><div class="obj $name"><div class="obj-text">$name</div></div></div></div></div>"""

    @Test
    fun `an older class header is read as the class and its level`() {
        val blocks = WikidotParser().parse(
            """<div id="page-content">${scale("Keter", "1")}<p>It hums.</p>${scale("resplendent", "0")}</div>""",
        )
        assertEquals(Block.ClassBar(Acs(ObjectClass.KETER, 1, access = "Classified")), blocks[0])
        assertEquals(Block.ClassBar(Acs(ObjectClass.ESOTERIC, 0, containmentName = "Resplendent", access = "Classified")), blocks[2])
    }

    /** The oldest header: a table with an all but empty picture for the level. */
    private fun oldest(objectClass: String, access: String = "CLASSIFIED", more: String = "") = """
        <table class="scale EN-base"><tr>
          <td class="class1"><h1><span><span class="base false EN">2/0000</span> LEVEL <span class="base false EN">2/0000</span></span></h1>
            <h1><span>$access</span></h1></td>
          <td class="class1image" rowspan="2"><img src="https://scp-wiki.wdfiles.com/local--files/component%3Aold/lv2.png" class="image"/></td>
          <td class="item1 EN"><h1><span>Item #: SCP-0000</span></h1><h1><span>Object Class: $objectClass</span></h1>$more</td></tr></table>"""

    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html<p>It hums.</p></div>""")

    @Test
    fun `the oldest header, a table, is read as the class, its level and its access, without its picture`() {
        assertEquals(Block.ClassBar(Acs(ObjectClass.SAFE, 2, access = "Restricted")), parse(oldest("Safe", "RESTRICTED"))[0])
    }

    @Test
    fun `a class of its own in the oldest header stays as it is written`() {
        listOf("N/A", "Thaumiel/Uncontained").forEach {
            assertEquals(Block.ClassBar(Acs(ObjectClass.ESOTERIC, 2, containmentName = it, access = "Classified")), parse(oldest(it))[0])
        }
    }

    @Test
    fun `a class struck out twice over is one former class`() {
        val struck = """<span><del><span style="text-decoration: line-through;">Euclid</span></del> Safe</span>"""
        assertEquals(listOf("Euclid"), (parse(oldest(struck))[0] as Block.ClassBar).acs.formerly)
    }

    @Test
    fun `classes struck out in the oldest header are kept as former ones`() {
        val struck = """<span><span style="text-decoration: line-through;">Euclid</span> <s>Neutralized</s> Safe</span>"""
        assertEquals(
            Block.ClassBar(Acs(ObjectClass.SAFE, 2, access = "Classified", formerly = listOf("Euclid", "Neutralized"))),
            parse(oldest(struck))[0],
        )
    }

    @Test
    fun `a header table that says more than that stays a table`() {
        assertTrue(parse(oldest("Safe", more = "<p>Do not hum.</p>"))[0] is Block.Table)
        assertTrue(parse(oldest(""))[0] is Block.Table)
    }

    @Test
    fun `the page's class is the oldest header's when it has no other`() {
        val page = """<html><body><div id="page-title">SCP-0000</div><div id="page-content">${oldest("Keter")}<p>It hums.</p></div>
            <div id="page-info">page revision: 1</div></body></html>"""
        assertEquals(ObjectClass.KETER, WikiPage().article(page, "scp-0000")!!.acs?.containment)
    }

    @Test
    fun `the page's class is the first bar's`() {
        val page = """<html><body><div id="page-title">SCP-0000</div><div id="page-content">${scale(
            "Safe",
            "2",
        )}<p>It hums.</p>${scale("Keter", "4")}</div>
            <div id="page-info">page revision: 1</div></body></html>"""
        assertEquals(Acs(ObjectClass.SAFE, 2, access = "Classified"), WikiPage().article(page, "scp-0000")!!.acs)
    }

    @Test
    fun `a disruption or risk outside the system keeps its written word`() {
        assertEquals(
            Acs(ObjectClass.KETER, 3, disruptionName = "Glimmer", riskName = "Murky"),
            read(bar("clear-3 keter", "keter", "none", "glimmer", "murky")),
        )
        assertEquals(Acs(ObjectClass.SAFE, 3), read(bar("clear-3 safe", "safe", "null", "null", "{${'$'}risk-class}")))
        assertEquals(Acs(ObjectClass.NEUTRALIZED, 2), read(bar("clear-2", "neutralised", "none", "none", "none")))
    }

    @Test
    fun `reads every part of the bar`() {
        assertEquals(
            Acs(ObjectClass.EUCLID, 3, null, DisruptionClass.VLAM, RiskClass.CAUTION),
            read(bar("clear-3 euclid none vlam caution", "euclid", "none", "vlam", "caution")),
        )
    }

    @Test
    fun `a page that writes it has no class shows that word as its class`() {
        val acs = read(bar("clear-4 NULL none NULL NULL", "NULL", "none", "NULL", "NULL"))
        assertEquals(Acs(ObjectClass.ESOTERIC, 4, containmentName = "Null"), acs)
        assertEquals(Acs(ObjectClass.ESOTERIC, null, containmentName = "None"), read(bar("clear-N/A none", "none", "none", "none", "none")))
        assertEquals(null, read(bar("clear-3", "{${'$'}container-class}", "none", "none", "none")))
    }

    @Test
    fun `an esoteric class keeps its name`() {
        val acs = read(bar("clear-5 esoteric thaumiel keneq danger", "esoteric", "thaumiel", "keneq", "danger"))!!
        assertEquals(ObjectClass.ESOTERIC, acs.containment)
        assertEquals("Thaumiel", acs.secondaryClass)
        assertEquals(5, acs.clearanceLevel)
        assertEquals(ClassLabel(ObjectClass.ESOTERIC, "Thaumiel"), acs.label)
    }

    @Test
    fun `a containment class outside the list keeps its word`() {
        val acs = read(bar("clear-2 uncontained none amida critical", "uncontained", "none", "amida", "critical"))!!
        assertEquals(ObjectClass.ESOTERIC, acs.containment)
        assertEquals("Uncontained", acs.containmentName)
        assertEquals(ClassLabel(ObjectClass.ESOTERIC, "Uncontained"), acs.label)
        assertEquals(DisruptionClass.AMIDA, acs.disruption)
        assertEquals(RiskClass.CRITICAL, acs.risk)
    }

    @Test
    fun `fields the author didn't fill in are not given`() {
        val acs = read(
            bar(
                "clear-1 safe {\$secondary-class} {\$disruption-class} {\$risk-class}",
                "safe",
                "{\$secondary-class}",
                "{\$disruption-class}",
                "n/a",
            ),
        )!!
        assertEquals(Acs(ObjectClass.SAFE, 1, null, null, null), acs)
    }

    @Test
    fun `the words win over the names on the container`() {
        val acs = read(bar("clear-4 euclid none dark notice", "keter", "thaumiel", "dark", "notice"))!!
        assertEquals(ObjectClass.KETER, acs.containment)
        // Only an esoteric class is named by its secondary class.
        assertEquals(ClassLabel(ObjectClass.KETER), acs.label)
    }

    @Test
    fun `a bar that names no class can't be read`() {
        assertNull(read(bar("", "", "", "", "")))
    }

    @Test
    fun `every bar stays where it is, also when wrapped`() {
        val one = bar("clear-3 euclid none vlam caution", "euclid", "none", "vlam", "caution")
        val later = bar("clear-5 keter none amida critical", "keter", "none", "amida", "critical")
        val euclid = Block.ClassBar(Acs(ObjectClass.EUCLID, 3, null, DisruptionClass.VLAM, RiskClass.CAUTION))
        assertEquals(
            listOf(
                euclid,
                Block.Paragraph(listOf(app.redacted.reader.model.Span.Text("It changed."))),
                Block.ClassBar(Acs(ObjectClass.KETER, 5, null, DisruptionClass.AMIDA, RiskClass.CRITICAL)),
            ),
            WikidotParser().parse("""<div id="page-content">$one<p>It changed.</p>$later</div>"""),
        )
        assertEquals(listOf(euclid), WikidotParser().parse("""<div id="page-content"><div class="anom-bar-esoteric">$one</div></div>"""))
        val unread = WikidotParser().parse("""<div id="page-content">${bar("", "", "", "", "")}</div>""").single()
        assertTrue(unread is Block.Unsupported)
    }

    @Test
    fun `a bar the page hides is no bar to show`() {
        val page = readHtml(
            """<div style="display: none !important;">${bar(
                "clear-3 euclid none vlam caution",
                "euclid",
                "none",
                "vlam",
                "caution",
            )}</div>""",
        ).body().also(Styles.NONE::apply)
        assertEquals(0, readableBars(page))
    }
}
