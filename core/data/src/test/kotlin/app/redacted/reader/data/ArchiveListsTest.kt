package app.redacted.reader.data

import app.redacted.reader.model.numbersIn
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Collections

class ArchiveListsTest {
    @get:Rule
    val temporary = TemporaryFolder()
    private val folder get() = File(temporary.root, "archive")
    private val wiki = MockWebServer()
    private var now = System.currentTimeMillis()
    private val asked = Collections.synchronizedList(mutableListOf<String>())

    /** What the wiki answers for a page; its ten lists if a test doesn't change it. */
    private var answer: (page: String) -> MockResponse = { page(list(it)) }

    @Before
    fun start() {
        wiki.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val page = request.url.encodedPath.removePrefix("/")
                asked += page
                return answer(page)
            }
        }
        wiki.start()
    }

    @After
    fun stop() = wiki.close()

    private fun lists(address: String = wiki.url("/").toString()) = ArchiveLists({ folder }, { now }) { WikiClient(wikiHttp("1", encryptedOnly = false), WikiBase(address)) { 0L } }

    private fun page(html: String, code: Int = 200) = MockResponse.Builder().code(code).body(html).setHeader("Content-Type", "text/html;charset=UTF-8").build()

    private fun list(page: String, title: String = "Shed", numbers: Int = 1000): String {
        val series = page.removePrefix("scp-series").removePrefix("-").ifEmpty { "1" }.toInt() - 1
        return numbersIn(series).take(numbers).joinToString("", """<div id="page-content"><ul>""", "</ul></div>") {
            """<li><a href="/scp-${it.toString().padStart(3, '0')}">SCP-$it</a> - $title $it</li>"""
        }
    }

    @Test
    fun `the wanted series comes first, then the others`() = runBlocking {
        val lists = lists()
        lists.refresh(first = 6)
        assertEquals(listOf("scp-series-7", "scp-series", "scp-series-2"), asked.take(3))
        assertEquals(10, asked.toSet().size)
        assertEquals(9999, lists.files.value.size)
        assertEquals("Shed 6001", lists.files.value[6001]?.title)
    }

    @Test
    fun `kept lists show without the wiki`() = runBlocking {
        lists().refresh()
        val offline = lists("http://no-such-host.invalid/")
        now += DAY
        offline.refresh()
        assertEquals("Shed 173", offline.files.value[173]?.title)
        assertEquals(9999, offline.files.value.size)
    }

    @Test
    fun `a list is asked for again after a day, not before`() = runBlocking {
        lists().refresh()
        now += DAY - 60_000
        lists().refresh()
        assertEquals(10, asked.size)
        now += 120_000
        answer = { page(list(it, title = "Barn")) }
        val lists = lists()
        lists.refresh()
        assertEquals(20, asked.size)
        assertEquals("Barn 173", lists.files.value[173]?.title)
    }

    @Test
    fun `a list that lost most of its numbers doesn't replace the kept one`() = runBlocking {
        lists().refresh()
        now += 2 * DAY
        answer = { page(list(it, title = "Barn", numbers = if (it == "scp-series-2") 800 else 1000)) }
        val lists = lists()
        lists.refresh()
        assertEquals("Shed 1173", lists.files.value[1173]?.title)
        assertEquals("Barn 2173", lists.files.value[2173]?.title)
        assertEquals("asked once each", 20, asked.size)
    }

    @Test
    fun `a list that can't be used is asked for again after a day, not at every visit`() = runBlocking {
        answer = { page(list(it, numbers = 100)) }
        val lists = lists()
        repeat(3) { lists.refresh() }
        assertEquals(10, asked.size)
        now += DAY
        lists.refresh()
        assertEquals(20, asked.size)
    }

    @Test
    fun `after an error the rest waits for the next time`() = runBlocking {
        answer = { if (it == "scp-series-3") page("Sorry", code = 503) else page(list(it)) }
        val lists = lists()
        lists.refresh()
        assertEquals(listOf("scp-series", "scp-series-2", "scp-series-3"), asked.toList())
        assertEquals("Shed 1173", lists.files.value[1173]?.title)
        assertNull(lists.files.value[2173])
        answer = { page(list(it)) }
        lists().refresh()
        assertEquals("only what is missing", 3 + 8, asked.size)
    }

    @Test
    fun `a damaged file is fetched again`() = runBlocking {
        lists().refresh()
        folder.listFiles()!!.minBy { it.name }.writeText("[{\"number\":")
        val lists = lists()
        lists.refresh()
        assertEquals(11, asked.size)
        assertEquals(9999, lists.files.value.size)
    }

    @Test
    fun `two at the same time ask once`() = runBlocking {
        val lists = lists()
        listOf(async { lists.refresh() }, async { lists.refresh(first = 4) }).awaitAll()
        assertEquals(10, asked.size)
    }

    @Test
    fun `nothing half-written stays behind`() = runBlocking {
        lists().refresh()
        assertTrue(folder.list()!!.all { it.endsWith(".json") })
    }

    private companion object {
        const val DAY = 24 * 60 * 60 * 1000L
    }
}
