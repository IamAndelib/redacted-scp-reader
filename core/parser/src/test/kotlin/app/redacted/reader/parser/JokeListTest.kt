package app.redacted.reader.parser

import app.redacted.reader.model.ListedFile
import org.junit.Assert.assertEquals
import org.junit.Test

/** The forms are those of the wiki's list of jokes; the numbers and titles are made up. */
class JokeListTest {
    private fun list(vararg lines: String) = jokeList("""<div id="page-content"><ul>${lines.joinToString("") { "<li>$it</li>" }}</ul></div>""")

    @Test
    fun `jokes with a number are read, by number`() = assertEquals(
        listOf(ListedFile(9, "Nine Lamps", slug = "scp-009-j"), ListedFile(173, "The Orchard Sneezes", slug = "scp-173-j")),
        list("""<a href="/scp-173-j">SCP-173-J</a> - The Orchard Sneezes""", """<a href="/scp-009-j">SCP-009-J</a> - Nine Lamps"""),
    )

    @Test
    fun `the address counts, not what the link says, and a title may be drawn or missing its dash`() = assertEquals(
        listOf(3 to "Shed", 40 to "Big Kettle", 12954 to ""),
        list(
            """<a href="/scp-003-j">SCP-:3-J</a> - Shed""",
            """<a href="http://scp-wiki.wikidot.com/scp-040-j">SCP-040-J!</a> <span style="color: red"><strong>Big</strong> Kettle</span>""",
            """<a href="/scp-12954-j">SCP-12954-J</a>""",
        ).map { it.number to it.title },
    )

    @Test
    fun `what has no number of its own, or isn't written, is left out`() = assertEquals(
        emptyList<ListedFile>(),
        list(
            """<a href="/scp-lamp-j">SCP-LAMP-J</a> - A name""",
            """<a class="newpage" href="/scp-2109-j">SCP-2109-J</a> - Not there yet""",
            """<strong>Jokes are hard.</strong> See <a href="/scp-173">SCP-173</a>.""",
            """<a href="https://example.com/scp-173-j">SCP-173-J</a> - Elsewhere""",
        ),
    )
}
