package app.redacted.reader.data

import app.redacted.reader.data.PageResult.Failed
import app.redacted.reader.data.PageResult.NotFound
import app.redacted.reader.data.PageResult.Offline
import app.redacted.reader.data.PageResult.Page
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class WikiClientTest {
    private val wiki = MockWebServer()
    private var now = 0L

    @Before
    fun start() = wiki.start()

    @After
    fun stop() = wiki.close()

    private fun client(base: String = wiki.url("/").toString()) = WikiClient(wikiHttp("1.2.3", encryptedOnly = false, callTimeout = 800.milliseconds), WikiBase(base)) { now }

    @Test
    fun `gets a page and says only which app is asking`() = runBlocking {
        wiki.answer(body = "<p>Grüße</p>")
        assertEquals(Page("scp-173", "<p>Grüße</p>"), client().page("scp-173"))
        val request = wiki.takeRequest()
        assertEquals("/scp-173", request.url.encodedPath)
        assertEquals("REDACTED-Reader/1.2.3", request.headers["User-Agent"])
        assertNull(request.headers["Cookie"])
    }

    @Test
    fun `gets a part of a file`() = runBlocking {
        wiki.answer(body = "<p>on</p>")
        assertEquals(PageResult.Page("scp-2", "<p>on</p>"), client().page("scp-2", part = 3))
        assertEquals("/scp-2/offset/3", wiki.takeRequest().url.encodedPath)
    }

    @Test
    fun `follows the wiki to another page`() = runBlocking {
        wiki.answer(301, "", "Location" to wiki.url("/taboo").toString())
        wiki.answer(body = "here")
        assertEquals(Page("taboo", "here"), client().page("scp-4000"))
    }

    @Test
    fun `doesn't follow to another server or in circles`() = runBlocking {
        val stranger = MockWebServer().apply { start() }
        wiki.answer(302, "", "Location" to stranger.url("/scp-173").toString())
        assertEquals(Failed, client().page("scp-173"))
        assertEquals(0, stranger.requestCount)
        stranger.close()
        repeat(10) { wiki.answer(302, "", "Location" to "/scp-173") }
        assertEquals(Failed, client().page("scp-173"))
    }

    @Test
    fun `knows when a page doesn't exist`() = runBlocking {
        wiki.answer(404, "nothing here")
        assertEquals(NotFound, client().page("scp-9999"))
    }

    @Test
    fun `leaves the wiki alone for 30 seconds after an error`() = runBlocking {
        val client = client()
        wiki.answer(500)
        assertEquals(Failed, client.page("scp-173"))
        now += 29_000
        assertEquals(Failed, client.page("scp-173"))
        assertEquals(1, wiki.requestCount)
        now += 1_000
        wiki.answer(body = "back")
        assertEquals(Page("scp-173", "back"), client.page("scp-173"))
    }

    @Test
    fun `waits as long as the wiki asks, up to ten minutes`() = runBlocking {
        val client = client()
        wiki.answer(429, "", "Retry-After" to "60")
        client.page("scp-173")
        now += 59_000
        client.page("scp-173")
        assertEquals(1, wiki.requestCount)
        now += 1_000
        wiki.answer(503, "", "Retry-After" to "999999")
        client.page("scp-173")
        assertEquals(2, wiki.requestCount)
        now += 599_000
        client.page("scp-173")
        assertEquals(2, wiki.requestCount)
        now += 1_000
        wiki.answer(body = "back")
        assertEquals(Page("scp-173", "back"), client.page("scp-173"))
    }

    @Test
    fun `understands a date to come back at`() = runBlocking {
        val client = client()
        wiki.answer(503, "", "Date" to "Sun, 20 Dec 2026 12:00:00 GMT", "Retry-After" to "Sun, 20 Dec 2026 12:02:00 GMT")
        client.page("scp-173")
        now += 119_000
        client.page("scp-173")
        assertEquals(1, wiki.requestCount)
        now += 1_000
        wiki.answer(body = "back")
        assertEquals(Page("scp-173", "back"), client.page("scp-173"))
    }

    @Test
    fun `tells no internet from a wiki that doesn't answer`() = runBlocking {
        assertEquals(Offline, client("http://no-such-host.invalid/").page("scp-173"))
        val gone = MockWebServer().apply { start() }
        val address = gone.url("/").toString()
        gone.close()
        assertEquals(Offline, client(address).page("scp-173"))
        wiki.enqueue(MockResponse.Builder().body("late").headersDelay(5, TimeUnit.SECONDS).build())
        assertEquals(Failed, client().page("scp-173"))
    }

    @Test
    fun `refuses an answer that is cut off or far too long`() = runBlocking {
        wiki.enqueue(
            MockResponse.Builder().setHeader(
                "Content-Type",
                "text/html",
            ).body("x".repeat(200_000)).onResponseBody(SocketEffect.CloseSocket()).build(),
        )
        assertEquals(Failed, client().page("scp-173"))
        wiki.answer(body = "x".repeat(5_000_001))
        assertEquals(Failed, client().page("scp-173"))
    }

    @Test
    fun `stops when nobody waits for the page any more`() = runBlocking {
        val http = wikiHttp("1", encryptedOnly = false, callTimeout = 20.seconds)
        val patient = WikiClient(http, WikiBase(wiki.url("/").toString())) { now }
        wiki.enqueue(MockResponse.Builder().body("late").headersDelay(10, TimeUnit.SECONDS).build())
        val loading = async(start = CoroutineStart.UNDISPATCHED) { patient.page("scp-173") }
        wiki.takeRequest()
        assertEquals(1, http.dispatcher.runningCallsCount())
        loading.cancelAndJoin()
        val stopped = measureTime { while (http.dispatcher.runningCallsCount() > 0) Thread.sleep(10) }
        assertTrue("$stopped", stopped < 2.seconds)
    }
}
