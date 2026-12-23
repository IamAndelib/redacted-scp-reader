package app.redacted.reader.data

import app.redacted.reader.model.Proposal
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class KeptListTest {
    @get:Rule
    val phone = TemporaryFolder()
    private val file get() = File(phone.root, "archive/proposals.json")
    private val wiki = MockWebServer()
    private var now = System.currentTimeMillis()
    private var asked = 0
    private var answer: () -> MockResponse = { page(list("Lamp", 64)) }

    @Before
    fun start() {
        wiki.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = answer().also { asked++ }
        }
        wiki.start()
    }

    @After
    fun stop() = wiki.close()

    /** As after a restart. */
    private fun lists(address: String = wiki.url("/").toString()) = KeptList(ProposalForm, { file }, { now }) { WikiClient(wikiHttp("1", encryptedOnly = false), WikiBase(address)) { 0L } }

    private fun page(html: String, code: Int = 200) = MockResponse.Builder().code(code).body(html).setHeader("Content-Type", "text/html").build()

    private fun list(title: String, count: Int) = List(count) { """<p><a href="/lamp-$it">CODE NAME: Dr. $it</a> - $title $it</p>""" }
        .joinToString("", """<div id="page-content"><div><div class="divider">Series 1</div>""", "</div></div>")

    private val ListSource<Proposal>.first get() = entries.value.firstOrNull()?.title

    @Test
    fun `the list is kept, and there without the wiki`() = runBlocking {
        assertEquals(ListAnswer.HERE, lists().refresh())
        now += 2 * DAY
        val offline = lists("http://no-such-host.invalid/")
        assertEquals(ListAnswer.HERE, offline.refresh())
        assertEquals("Lamp 0", offline.first)
        assertEquals(64, offline.entries.value.size)
    }

    @Test
    fun `it is asked for again after a day, not before`() = runBlocking {
        lists().refresh()
        answer = { page(list("Shed", 65)) }
        now += DAY - 60_000
        lists().refresh()
        assertEquals(1, asked)
        now += 120_000
        assertEquals("Shed 0", lists().apply { refresh() }.first)
    }

    @Test
    fun `without a list it says why, and trying again asks again`() = runBlocking {
        assertEquals(ListAnswer.OFFLINE, lists("http://no-such-host.invalid/").refresh())
        answer = { page(list("Lamp", 3)) }
        val lists = lists()
        assertEquals(ListAnswer.FAILED, lists.refresh())
        answer = { page(list("Lamp", 64)) }
        assertEquals(ListAnswer.HERE, lists.refresh())
    }

    @Test
    fun `a list that lost most of its lines doesn't replace the kept one`() = runBlocking {
        lists().refresh()
        answer = { page(list("Shed", 3)) }
        now += 2 * DAY
        val lists = lists()
        repeat(3) { assertEquals(ListAnswer.HERE, lists.refresh()) }
        assertEquals("Lamp 0", lists.first)
        assertEquals("not at every visit", 2, asked)
    }

    @Test
    fun `a damaged file is fetched again`() = runBlocking {
        lists().refresh()
        file.writeText("[{")
        assertEquals("Lamp 0", lists().apply { refresh() }.first)
        assertEquals(2, asked)
    }

    private companion object {
        const val DAY = 24 * 60 * 60 * 1000L
    }
}
