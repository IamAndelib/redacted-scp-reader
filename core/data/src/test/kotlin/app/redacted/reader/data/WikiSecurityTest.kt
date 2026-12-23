package app.redacted.reader.data

import app.redacted.reader.data.PageResult.Failed
import app.redacted.reader.data.PageResult.NotFound
import app.redacted.reader.data.PageResult.Page
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.QueueDispatcher
import okhttp3.Request
import okhttp3.TlsVersion
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import okio.Buffer
import okio.GzipSink
import okio.buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetAddress
import java.net.UnknownServiceException
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTimedValue

/** What a broken or taken over wiki, or someone on the same network, could try. */
class WikiSecurityTest {
    private val wiki = MockWebServer()

    @Before
    fun start() = wiki.start()

    @After
    fun stop() = wiki.close()

    private fun client() = WikiClient(wikiHttp("1", encryptedOnly = false, callTimeout = 2.seconds), WikiBase(wiki.url("/").toString())) {
        0L
    }

    @Test
    fun `without encryption nothing is sent`() {
        val http = wikiHttp("1", encryptedOnly = true)
        assertThrows(UnknownServiceException::class.java) {
            http.newCall(Request.Builder().url(wiki.url("/scp-173")).build()).execute()
        }
        assertEquals(0, wiki.requestCount)
    }

    /** [names] are the servers the certificate is for. The client trusts [trusted] in place of the phone's list. */
    private fun encrypted(names: List<String>, authority: HeldCertificate, trusted: HeldCertificate): PageResult {
        val own = HeldCertificate.Builder().signedBy(authority).apply { names.forEach(::addSubjectAlternativeName) }.build()
        wiki.useHttps(HandshakeCertificates.Builder().heldCertificate(own, authority.certificate).build().sslSocketFactory())
        val phone = HandshakeCertificates.Builder().addTrustedCertificate(trusted.certificate).build()
        val http = wikiHttp("1", encryptedOnly = true, callTimeout = 5.seconds).newBuilder()
            .sslSocketFactory(phone.sslSocketFactory(), phone.trustManager).build()
        wiki.answer(body = "page")
        return runBlocking { WikiClient(http, WikiBase(wiki.url("/").toString())) { 0L }.page("scp-173") }
    }

    /** What the frame of a page gives when the wiki forwards it [to] another address; every name leads to the test's server. */
    private fun framed(to: (port: Int) -> String): String? {
        val everywhere = wikiHttp("1", encryptedOnly = false, callTimeout = 2.seconds).newBuilder().dns { listOf(InetAddress.getLoopbackAddress()) }.build()
        wiki.enqueue(MockResponse.Builder().code(302).setHeader("Location", to(wiki.port)).build())
        wiki.answer(body = "frame")
        return runBlocking { WikiClient(everywhere, WikiBase("http://wiki.example.org:${wiki.port}/")) { 0L }.frame("/scp-0000/html/1") }
    }

    @Test
    fun `a frame may be on the server of the wiki's files`() {
        assertEquals("frame", framed { "http://wiki.wdfiles.com:$it/local--html/scp-0000/1/" })
        assertEquals(2, wiki.requestCount)
    }

    @Test
    fun `a frame may be nowhere else`() {
        val elsewhere = listOf<(Int) -> String>(
            { "http://example.com:$it/local--html/scp-0000/1/" },
            { "http://wdfiles.com.example.com:$it/local--html/scp-0000/1/" },
            { "http://wiki.wdfiles.com:$it/local--files/scp-0000/1" },
            { "https://wiki.wdfiles.com:$it/local--html/scp-0000/1/" },
        )
        elsewhere.forEachIndexed { index, to ->
            assertNull(framed(to))
            assertEquals("only the wiki itself was asked", 1, wiki.requestCount - index)
            // Takes the answer nobody asked for off the line.
            wiki.dispatcher = QueueDispatcher()
        }
    }

    private fun authority() = HeldCertificate.Builder().certificateAuthority(0).build()

    @Test
    fun `a wiki with a proper certificate is read`() {
        val known = authority()
        assertEquals(Page("scp-173", "page"), encrypted(listOf(wiki.hostName), known, known))
    }

    @Test
    fun `a certificate that nobody vouches for is refused`() {
        assertEquals(Failed, encrypted(listOf(wiki.hostName), authority(), authority()))
        assertEquals(0, wiki.requestCount)
    }

    @Test
    fun `a certificate for another server is refused`() {
        val known = authority()
        assertEquals(Failed, encrypted(listOf("example.org"), known, known))
        assertEquals(0, wiki.requestCount)
    }

    @Test
    fun `old kinds of encryption aren't offered`() {
        val spec = wikiHttp("1", encryptedOnly = true).connectionSpecs.single()
        assertEquals(setOf(TlsVersion.TLS_1_2, TlsVersion.TLS_1_3), spec.tlsVersions!!.toSet())
    }

    @Test
    fun `a small answer that unpacks to something huge is refused`() = runBlocking {
        val packed = Buffer()
        GzipSink(packed).buffer().use { out -> repeat(200) { out.write(ByteArray(1_000_000)) } }
        assertTrue(packed.size < 300_000)
        wiki.enqueue(
            MockResponse.Builder().setHeader("Content-Type", "text/html").setHeader("Content-Encoding", "gzip")
                .body(packed).build(),
        )
        assertEquals(Failed, client().page("scp-173"))
    }

    @Test
    fun `an answer that trickles in can't hold the app up`() = runBlocking {
        wiki.enqueue(
            MockResponse.Builder().setHeader("Content-Type", "text/html").body("x".repeat(10_000))
                .throttleBody(10, 100, TimeUnit.MILLISECONDS).build(),
        )
        val (result, time) = measureTimedValue { client().page("scp-173") }
        assertEquals(Failed, result)
        assertTrue("$time", time < 5.seconds)
    }

    @Test
    fun `only a web page is read`() = runBlocking {
        listOf("application/octet-stream", "image/png", "application/vnd.android.package-archive").forEach {
            wiki.answer(200, "<p>no</p>", "Content-Type" to it)
            assertEquals(it, Failed, client().page("scp-173"))
        }
    }

    @Test
    fun `forwards only to a page of the wiki, not to any address on it`() = runBlocking {
        listOf("/forum/t-1/scp-173", "/", "/scp-173?a=b", "/%2e%2e%2fx", "/a%00b", "//user@${wiki.hostName}:${wiki.port}/x").forEach {
            val before = wiki.requestCount
            wiki.answer(302, "", "Location" to it)
            assertEquals(it, Failed, client().page("scp-4000"))
            assertEquals(it, before + 1, wiki.requestCount)
        }
    }

    @Test
    fun `asks for nothing that isn't a page name`() = runBlocking {
        listOf("", "..", "a/b", "a?b", "a b", "ä", "x".repeat(300)).forEach {
            assertEquals(it, NotFound, client().page(it))
        }
        assertEquals(0, wiki.requestCount)
    }

    @Test
    fun `cookies from the wiki are never sent back`() = runBlocking {
        val client = client()
        wiki.answer(200, "one", "Set-Cookie" to "id=reader-1; Max-Age=999999")
        wiki.answer(200, "two")
        assertEquals(Page("scp-1", "one"), client.page("scp-1"))
        client.page("scp-2")
        wiki.takeRequest()
        val second = wiki.takeRequest()
        assertNull(second.headers["Cookie"])
        assertNull(second.headers["Referer"])
        assertEquals(setOf("Host", "Connection", "Accept-Encoding", "User-Agent"), second.headers.names())
    }
}
