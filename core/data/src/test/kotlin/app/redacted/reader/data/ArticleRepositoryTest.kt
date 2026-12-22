package app.redacted.reader.data

import app.redacted.reader.model.Credit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class ArticleRepositoryTest {
    private val wiki = MockWebServer()
    private val facts = ShippedFacts { if (it == "authors.tsv") "scp-364\tMara Vale\tAUTHOR\nscp-365\tIno\tAUTHOR\n" else "" }
    private var now = System.currentTimeMillis()

    @get:Rule
    val phone = TemporaryFolder()
    private val repository by lazy { repository() }

    /** As after a restart of the app: only the files are left. */
    private fun repository(address: String = wiki.url("/").toString()) = ArticleRepository(facts, KeptPages({ File(phone.root, "pages") }, { now }), { now }) {
        WikiClient(wikiHttp("1", encryptedOnly = false), WikiBase(address)) { 0L }
    }

    private fun offline() = repository("http://no-such-host.invalid/")

    @Before
    fun start() = wiki.start()

    @After
    fun stop() = wiki.close()

    private suspend fun title(slug: String) = (repository.open(slug) as ArticleResult.Ready).article.title

    @Test
    fun `opens a page once and remembers it`() = runBlocking {
        wiki.answer(body = completePage("SCP-173"))
        repeat(2) { assertEquals("SCP-173", title("scp-173")) }
        assertEquals(1, wiki.requestCount)
    }

    @Test
    fun `remembers a page under both of its addresses`() = runBlocking {
        wiki.answer(301, "", "Location" to "/taboo")
        wiki.answer(body = completePage("SCP-4000"))
        val article = (repository.open("scp-4000") as ArticleResult.Ready).article
        assertEquals("taboo", article.slug)
        title("scp-4000")
        title("taboo")
        assertEquals(2, wiki.requestCount)
    }

    @Test
    fun `a page that names nobody gets the author the app knows`() = runBlocking {
        wiki.answer(body = completePage("SCP-364"))
        assertEquals(listOf(Credit("Mara Vale")), credits("scp-364"))
        wiki.answer(body = completePage("SCP-366"))
        assertEquals(emptyList<Credit>(), credits("scp-366"))
    }

    @Test
    fun `a page's own author stands`() = runBlocking {
        val box = """<div class="licensebox"><blockquote><p>“SCP-365” by Orla, from the SCP Wiki.</p></blockquote></div>"""
        wiki.answer(body = completePage("SCP-365").replace("<p>It hums.</p>", "<p>It hums.</p>$box"))
        assertEquals(listOf(Credit("Orla")), credits("scp-365"))
    }

    private suspend fun credits(slug: String) = (repository.open(slug) as ArticleResult.Ready).article.credits

    @Test
    fun `never shows half a page, and asks again next time`() = runBlocking {
        wiki.answer(body = completePage("SCP-173").substringBefore("<div id=\"page-info\""))
        assertEquals(ArticleResult.Failed, repository.open("scp-173"))
        wiki.answer(body = completePage("SCP-173"))
        assertEquals("SCP-173", title("scp-173"))
    }

    @Test
    fun `passes on why a page can't be shown`() = runBlocking {
        wiki.answer(404)
        assertEquals(ArticleResult.NotFound, repository.open("scp-9999"))
        wiki.answer(500)
        assertEquals(ArticleResult.Failed, repository.open("scp-173"))
        assertEquals(ArticleResult.Offline, offline().open("scp-173"))
    }

    @Test
    fun `asks for one page at a time`() = runBlocking {
        val open = AtomicInteger()
        val most = AtomicInteger()
        wiki.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                most.accumulateAndGet(open.incrementAndGet(), ::maxOf)
                Thread.sleep(100)
                open.decrementAndGet()
                return MockResponse.Builder().body(completePage(request.url.encodedPath)).build()
            }
        }
        (1..4).map { async { repository.open("scp-$it") } }.awaitAll()
        assertEquals(4, wiki.requestCount)
        assertEquals(1, most.get())
    }

    private suspend fun ArticleSource.ready(slug: String = "scp-173") = open(slug) as ArticleResult.Ready

    @Test
    fun `a page that was opened is there without the wiki, under both addresses`() = runBlocking {
        wiki.answer(301, "", "Location" to "/taboo")
        wiki.answer(body = completePage("SCP-4000"))
        title("scp-4000")
        val offline = offline()
        assertEquals("SCP-4000", offline.ready("scp-4000").article.title)
        assertEquals("taboo", offline.ready("taboo").article.slug)
        assertEquals(ArticleResult.Offline, offline.open("scp-173"))
    }

    @Test
    fun `a new text is for the next time, and says so once`() = runBlocking {
        wiki.answer(body = completePage("SCP-173"))
        repository.ready()
        now += DAY
        wiki.answer(body = completePage("SCP-173").replace("It hums.", "It hums louder."))
        assertNull(repository.refresh("scp-173"))
        assertTrue(repository.ready().revised)
        val restarted = offline()
        assertTrue(restarted.ready().revised)
        assertTrue("$restarted", "louder" in restarted.ready().article.blocks.toString())
        // The reader opened it: next time it is nothing new.
        restarted.refresh("scp-173")
        assertFalse(restarted.ready().revised)
    }

    @Test
    fun `another rating is no other text`() = runBlocking {
        wiki.answer(body = completePage("SCP-173"))
        repository.ready()
        now += DAY
        wiki.answer(body = completePage("SCP-173").replace("<body>", "<body><!-- another -->"))
        repository.refresh("scp-173")
        assertEquals(2, wiki.requestCount)
        assertFalse(repository.ready().revised)
    }

    @Test
    fun `asks again only after an hour`() = runBlocking {
        wiki.answer(body = completePage("SCP-173"))
        repository.ready()
        assertNull(repository.refresh("scp-173"))
        assertEquals(1, wiki.requestCount)
    }

    @Test
    fun `tells from when the text is when the wiki doesn't give a newer one, and keeps it`() = runBlocking {
        wiki.answer(body = completePage("SCP-173"))
        repository.ready()
        // Files keep the time in seconds on some phones.
        val then = now / 1000
        now += DAY
        assertEquals(then, offline().refresh("scp-173")!! / 1000)
        for (answer in listOf(404 to "", 500 to "", 200 to completePage("SCP-173").substringBefore("<div id=\"page-info\""))) {
            wiki.answer(answer.first, answer.second)
            assertEquals("$answer", then, repository().refresh("scp-173")!! / 1000)
            assertEquals("SCP-173", offline().ready().article.title)
        }
    }

    @Test
    fun `a file that is opened doesn't wait for a quiet refresh`() = runBlocking {
        wiki.answer(body = completePage("SCP-173"))
        repository.ready()
        now += DAY
        val refreshes = CountDownLatch(1)
        val opened = CountDownLatch(1)
        wiki.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.url.encodedPath == "/scp-173") {
                    refreshes.countDown()
                    opened.await(5, TimeUnit.SECONDS)
                }
                return MockResponse.Builder().body(completePage(request.url.encodedPath)).setHeader("Content-Type", "text/html").build()
            }
        }
        val refresh = async(Dispatchers.IO) { repository.refresh("scp-173") }
        withContext(Dispatchers.IO) { refreshes.await(5, TimeUnit.SECONDS) }
        withTimeout(3000) { repository.ready("scp-2") }
        withTimeout(3000) { repository.ready("scp-173") }
        opened.countDown()
        refresh.await()
        Unit
    }

    private companion object {
        const val DAY = 24 * 60 * 60 * 1000L
    }

    @Test
    fun `a new text that doesn't fit on a full phone leaves the old one, which isn't called new`() = runBlocking {
        wiki.answer(body = completePage("SCP-173"))
        repository.ready()
        now += DAY
        // Nothing can be written beside the kept page.
        File(phone.root, "pages/scp-173.html.gz.new/in the way").mkdirs()
        wiki.answer(body = completePage("SCP-173").replace("It hums.", "It hums louder."))
        repository.refresh("scp-173")
        for (source in listOf(repository, offline())) {
            assertFalse("$source", "louder" in source.ready().article.blocks.toString())
            assertFalse("$source", source.ready().revised)
        }
    }
}
