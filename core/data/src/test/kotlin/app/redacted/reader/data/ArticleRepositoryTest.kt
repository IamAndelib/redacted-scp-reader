package app.redacted.reader.data

import app.redacted.reader.model.Credit
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class ArticleRepositoryTest {
    private val wiki = MockWebServer()
    private val facts = ShippedFacts { if (it == "authors.tsv") "scp-364\tMara Vale\tAUTHOR\nscp-365\tIno\tAUTHOR\n" else "" }
    private val repository by lazy {
        ArticleRepository(facts) { WikiClient(wikiHttp("1", encryptedOnly = false), WikiBase(wiki.url("/").toString())) { 0L } }
    }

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
    fun `forgets the oldest of more than ten pages`() = runBlocking {
        (1..11).forEach {
            wiki.answer(body = completePage("$it"))
            title("scp-$it")
        }
        title("scp-11")
        assertEquals(11, wiki.requestCount)
        wiki.answer(body = completePage("1 again"))
        assertEquals("1 again", title("scp-1"))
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
        val offline = ArticleRepository(facts) {
            WikiClient(wikiHttp("1", encryptedOnly = false), WikiBase("http://no-such-host.invalid/")) { 0L }
        }
        assertEquals(ArticleResult.Offline, offline.open("scp-173"))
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
}
