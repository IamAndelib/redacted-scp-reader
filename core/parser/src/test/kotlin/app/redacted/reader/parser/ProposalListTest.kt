package app.redacted.reader.parser

import app.redacted.reader.model.Proposal
import org.junit.Assert.assertEquals
import org.junit.Test

/** The forms are those of the wiki's page for 001; the names and titles are made up. */
class ProposalListTest {
    private fun page(list: String) = """<div id="page-content"><div class="yui-content">
        <div id="wiki-tab-0-0"><p><iframe src="/scp-001/html/1"></iframe></p></div>
        <div id="wiki-tab-0-1" style="display:none">$list</div></div>
        <p>Cite this page: <a href="/scp-001">SCP-001</a></p></div>"""

    @Test
    fun `the files stand under their series, with title and code name`() {
        val list = page(
            """<div class="divider">Series 1</div>
            <p><a href="/dr-lamp-s-proposal">CODE NAME: Dr. Lamp</a> - The First Lamp</p>
            <div class="divider">Series 10</div>
            <p><a href="/kettle">CODE NAME: Kettle/A. Shed</a> - Fog-Bound - Again</p>""",
        )
        assertEquals(
            listOf(Proposal("dr-lamp-s-proposal", "The First Lamp", "Dr. Lamp", 0), Proposal("kettle", "Fog-Bound - Again", "Kettle/A. Shed", 9)),
            proposalList(list),
        )
    }

    @Test
    fun `a name drawn as a picture and a whole address are read too`() {
        val list = page(
            """<div class="divider">Series 5</div>
            <p><a style="font-size: 0;background: url(https://wiki.example.org/name.gif)" href="/lamp-duty">CODE NAME: O. Orchard</a> - Lamp Duty</p>
            <p><a href="http://scp-wiki.wikidot.com/shed-001">CODE NAME: B. Shed</a> - Last Shed</p>""",
        )
        assertEquals(listOf("lamp-duty" to "Lamp Duty", "shed-001" to "Last Shed"), proposalList(list).map { it.slug to it.title })
        assertEquals("O. Orchard", proposalList(list).first().codeName)
    }

    @Test
    fun `what is no file of 001 is left out`() {
        val odd = page(
            """<p><a href="/early">CODE NAME: Early</a> - Before any series</p><div class="divider">Series 2</div>
            <p><a href="/licensing-guide">Licensing Guide</a></p><p>CODE NAME: Nobody - No link</p>
            <p><a href="https://example.com/x">CODE NAME: Elsewhere</a> - Not here</p><div class="divider">Notes</div>
            <p><a href="/note">CODE NAME: Note</a> - After the lists</p>""",
        )
        assertEquals(emptyList<Proposal>(), proposalList(odd))
        assertEquals(emptyList<Proposal>(), proposalList("<html><body>Sorry</body></html>"))
    }

    @Test
    fun `a heading with an impossible number is no series`() {
        val html = """<div id="page-content"><div><div class="divider">Series 99999999999</div><p><a href="/early">CODE NAME: Early</a> - A lamp</p></div></div>"""
        assertEquals(emptyList<Any>(), proposalList(html))
    }
}
