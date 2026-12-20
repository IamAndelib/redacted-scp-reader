package app.redacted.reader.parser

import app.redacted.reader.model.Acs
import app.redacted.reader.model.Block
import app.redacted.reader.model.ClassLabel
import app.redacted.reader.model.DisruptionClass
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.RiskClass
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

    @Test
    fun `reads every part of the bar`() {
        assertEquals(
            Acs(ObjectClass.EUCLID, 3, null, DisruptionClass.VLAM, RiskClass.CAUTION),
            read(bar("clear-3 euclid none vlam caution", "euclid", "none", "vlam", "caution")),
        )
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
        val acs = read(bar("clear-1 safe {\$secondary-class} {\$disruption-class} {\$risk-class}", "safe", "{\$secondary-class}", "{\$disruption-class}", "n/a"))!!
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
    fun `once read, the bar is no part of the story, also when wrapped`() {
        val one = bar("clear-3 euclid none vlam caution", "euclid", "none", "vlam", "caution")
        assertEquals(emptyList<Block>(), WikidotParser().parse("""<div id="page-content">$one</div>"""))
        assertEquals(emptyList<Block>(), WikidotParser().parse("""<div id="page-content"><div class="anom-bar-esoteric">$one</div></div>"""))
        val unread = WikidotParser().parse("""<div id="page-content">${bar("", "", "", "", "")}</div>""").single()
        assertTrue(unread is Block.Unsupported)
    }
}
