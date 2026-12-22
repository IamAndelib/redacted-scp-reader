package app.redacted.reader.parser

import app.redacted.reader.model.FileSearch
import app.redacted.reader.model.Found
import app.redacted.reader.model.ListedFile
import app.redacted.reader.model.SERIES
import app.redacted.reader.model.numbersIn
import app.redacted.reader.model.slugOf
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.time.measureTime

/** The titles are made up, their forms are the wiki's. */
class SeriesListTest {
    private fun list(series: Int, vararg lines: String) = seriesList(
        """<html><body><div id="side-bar"><ul><li><a href="/scp-005">SCP-005</a> - Of the menu</li></ul></div>
        <div id="page-content"><ul>${lines.joinToString("") { "<li>$it</li>" }}</ul></div></body></html>""",
        series,
    )

    @Test
    fun `reads numbers and titles in their order`() = assertEquals(
        listOf(ListedFile(2, "The \"Humming\" Shed"), ListedFile(3, "Lamp - Second")),
        list(0, """<a href="/scp-003">SCP-003</a> - Lamp - Second""", """<a href="/scp-002">SCP-002</a> - The &quot;Humming&quot; Shed"""),
    )

    @Test
    fun `the address gives the number, whatever the link says`() = assertEquals(
        listOf(ListedFile(4001, "A Quiet Shelf"), ListedFile(4002, "Or a Ladder")),
        list(4, """<a href="/scp-4001">SCP-∞</a> - A Quiet Shelf""", """<a href="/scp-4002">EE-77</a> – Or a Ladder"""),
    )

    @Test
    fun `a full address counts`() = assertEquals(
        listOf(ListedFile(9001, "Door")),
        list(9, """<a href="https://scp-wiki.wikidot.com/scp-9001">SCP-9001</a> - Door"""),
    )

    @Test
    fun `a file behind a page of its own opens where the list leads`() = assertEquals(
        listOf(ListedFile(1002, "Well", slug = "1002-warning"), ListedFile(1003, "Owl", slug = "scp-1003-j")),
        list(1, """<a href="/1002-warning">SCP-1002</a> - Well""", """<a href="/scp-1003-j">SCP-1003</a> - Owl"""),
    )

    @Test
    fun `a title in a span keeps its words`() = assertEquals(
        listOf(ListedFile(2001, "Red Kettle"), ListedFile(2002, "Blue Kettle, Boiled")),
        list(
            2,
            """<a href="/scp-2001">SCP-2001</a> <span style="color: red">- Red <em>Kettle</em></span>""",
            """<span><a href="/scp-2002">SCP-2002</a>, Blue Kettle<sup>, Boiled</sup></span>""",
        ),
    )

    @Test
    fun `a line without a title takes the link's words, or none when they are only the number`() = assertEquals(
        listOf(ListedFile(3001, "adrift"), ListedFile(3002, ""), ListedFile(3003, "")),
        list(
            3,
            """<a href="/scp-3001">adrift</a> -""",
            """<a href="/scp-3002">SCP-3002</a> -""",
            """<a href="/scp-3003">SCP-3003</a>&nbsp;""",
        ),
    )

    @Test
    fun `a struck number linked twice is one file`() = assertEquals(
        listOf(ListedFile(4100, "A Spoon in Fog")),
        list(4, """<s><a href="/scp-4100">SCP-4100</a></s> <a href="/scp-4100">SPOON</a> - A Spoon in Fog"""),
    )

    @Test
    fun `a link to a page that isn't there is unwritten`() = assertEquals(
        listOf(ListedFile(9500, "", written = false)),
        list(9, """<a class="newpage" href="/scp-9500">SCP-9500</a> - [ACCESS DENIED]"""),
    )

    @Test
    fun `hubs, tales, other series and parts of files are left out`() = assertEquals(
        listOf(ListedFile(1001, "Bell")),
        list(
            1,
            """<a href="/universe-hub">Hub</a> - Of things""",
            """<a href="/scp-series-2-tales-edition">Tales</a> - Of this series""",
            """<a href="/scp-001">SCP-001</a> - Elsewhere""",
            """<a href="/scp-1001-ex">SCP-1001-EX</a> - Told away""",
            """<a href="/scp-1001">SCP-1001</a> - Bell""",
        ),
    )

    @Test
    fun `a page that isn't a list has no files`() = assertEquals(emptyList<ListedFile>(), seriesList("<html>Sorry</html>", 0))

    /** The ten lists as the wiki sends them, in `$CORPUS/lists/`. Tests of them are skipped without them, see [CorpusTest]. */
    private fun wikisLists(): List<ListedFile> {
        val lists = List(SERIES) { File("${System.getenv("CORPUS")}/lists/scp-series${if (it == 0) "" else "-${it + 1}"}.html") }
        assumeTrue("CORPUS has no lists", lists.all { it.isFile })
        return lists.flatMapIndexed { series, file -> seriesList(file.readText(), series) }
    }

    @Test
    fun `the wiki's own lists have every number`() {
        val files = wikisLists()
        val every = (0 until SERIES).flatMap { numbersIn(it) }
        assertEquals("missing", emptyList<Int>(), every - files.map { it.number }.toSet())
        assertEquals(every.size, files.size)
        assertEquals(27, files.count { !it.written })
        println("Without a title: ${files.filter { it.written && it.title.isEmpty() }.map { it.number }}")
    }

    /** `$CORPUS/lists/searches.txt` has lines such as `typed words=173`. */
    @Test
    fun `searches for real titles put the right file first`() {
        val search = FileSearch(wikisLists())
        val lines = File("${System.getenv("CORPUS")}/lists/searches.txt").also { assumeTrue("no searches", it.isFile) }.readLines()
        val missed = lines.filter { line ->
            val (query, right) = line.split("=")
            var found = Found()
            val took = measureTime { found = search.find(query) }
            println("$query: $took, ${found.exact ?: found.files.take(3)}, read as ${found.readAs}")
            slugOf(right.takeWhile(Char::isDigit).toInt()) != (found.exact ?: found.files.firstOrNull()?.slug)
        }
        assertEquals("not first, of ${lines.size}", emptyList<String>(), missed)
    }
}
