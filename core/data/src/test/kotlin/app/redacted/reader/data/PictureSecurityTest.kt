package app.redacted.reader.data

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.net.SocketFactory

/**
 * What a picture's address, or the server behind it, could try. Every name leads to [server], with a certificate the client
 * trusts, so the rules are the ones of the app and only the last meter of the line is made up.
 */
class PictureSecurityTest {
    private val server = MockWebServer()
    private val authority = HeldCertificate.Builder().certificateAuthority(0).build()
    private val names = mutableMapOf<String, String>()
    private var now = 0L

    @Before
    fun start() {
        val own = HeldCertificate.Builder().signedBy(authority)
            .apply { listOf(WIKI, OTHER, "c.example.org").forEach(::addSubjectAlternativeName) }.build()
        server.useHttps(HandshakeCertificates.Builder().heldCertificate(own, authority.certificate).build().sslSocketFactory())
        server.start()
    }

    @After
    fun stop() = server.close()

    private fun client(trusted: HeldCertificate = authority): OkHttpClient {
        val phone = HandshakeCertificates.Builder().addTrustedCertificate(trusted.certificate).build()
        val lookup = Dns { listOf(InetAddress.getByName(names[it] ?: PUBLIC)) }
        return pictureHttp("1", { now }, dns = lookup).newBuilder()
            .sslSocketFactory(phone.sslSocketFactory(), phone.trustManager)
            .socketFactory(ToServer())
            .build()
    }

    private inner class ToServer : SocketFactory() {
        override fun createSocket(): Socket = object : Socket() {
            override fun connect(endpoint: SocketAddress?, timeout: Int) =
                super.connect(InetSocketAddress(server.hostName, server.port), timeout)
        }

        override fun createSocket(host: String, port: Int) = createSocket()
        override fun createSocket(host: String, port: Int, from: InetAddress, fromPort: Int) = createSocket()
        override fun createSocket(host: InetAddress, port: Int) = createSocket()
        override fun createSocket(host: InetAddress, port: Int, from: InetAddress, fromPort: Int) = createSocket()
    }

    private fun OkHttpClient.get(url: String): Response = newCall(Request.Builder().url(url).build()).execute()

    private fun refused(url: String, client: OkHttpClient = client()) {
        assertThrows(url, IOException::class.java) { client.get(url).use { it.body.bytes() } }
    }

    private fun forward(to: String) = server.answer(302, "", "Location" to to)

    @Test
    fun `fetches a picture and follows a forward on the wiki`() {
        forward("http://$WIKI/b.jpg")
        server.answer(body = "picture")
        assertEquals("picture", client().get("https://$WIKI/a.jpg").use { it.body.string() })
    }

    @Test
    fun `a picture of the wiki never leads to another server`() {
        listOf("https://$OTHER/a.jpg", "//$OTHER/a.jpg", "http://192.168.1.1/", "https://$WIKI:444/a", "https://u@$WIKI/a", "file:///etc/hosts").forEach {
            val before = server.requestCount
            forward(it)
            refused("https://$WIKI/a.jpg")
            assertEquals(it, before + 1, server.requestCount)
        }
    }

    @Test
    fun `a picture elsewhere may be forwarded, but never into the reader's network`() {
        forward("https://c.example.org/b.jpg")
        server.answer(body = "picture")
        assertEquals("picture", client().get("https://$OTHER/a.jpg").use { it.body.string() })
        listOf("https://127.0.0.1/a", "https://[::1]/a", "https://localhost/a", "https://192.168.1.1/a", "http://10.0.2.2/a", "https://c.example.org//").forEach {
            val before = server.requestCount
            forward(it)
            refused("https://$OTHER/a.jpg")
            assertEquals(it, before + 1, server.requestCount)
        }
    }

    @Test
    fun `a name that leads into the reader's network is refused`() {
        listOf(
            "127.0.0.1", "10.0.0.1", "172.16.0.1", "192.168.1.1", "169.254.169.254", "100.64.0.1", "0.0.0.0", "224.0.0.1", "198.18.0.1",
            "240.0.0.1", "::1", "::", "fe80::1", "fd00::1", "ff02::1", "64:ff9b::c0a8:101", "64:ff9b:1::c0a8:101", "2002:c0a8:101::1", "::c0a8:101", "::ffff:192.168.1.1",
        ).forEach {
            names[OTHER] = it
            refused("https://$OTHER/a.jpg")
            assertEquals(it, 0, server.requestCount)
        }
        listOf("2606:2800:220:1::1", "64:ff9b::5db8:d822").forEach {
            names[OTHER] = it
            server.answer(body = it)
            assertEquals(it, client().get("https://$OTHER/a.jpg").use { answer -> answer.body.string() })
        }
    }

    @Test
    fun `endless forwards end`() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse.Builder().code(302).setHeader("Location", "/again").build()
        }
        refused("https://$WIKI/a.jpg")
        assertTrue("${server.requestCount}", server.requestCount <= 6)
    }

    @Test
    fun `without encryption nothing is sent`() {
        refused("http://$WIKI/a.jpg")
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `refuses a forged certificate`() {
        refused("https://$WIKI/a.jpg", client(trusted = HeldCertificate.Builder().certificateAuthority(0).build()))
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `stops at 10 MB, also when the server names no size`() {
        val huge = { Buffer().write(ByteArray(10_000_001)) }
        server.enqueue(MockResponse.Builder().body(huge()).build())
        refused("https://$WIKI/a.jpg")
        server.enqueue(MockResponse.Builder().chunkedBody(huge(), 100_000).build())
        refused("https://$WIKI/a.jpg")
        server.enqueue(MockResponse.Builder().body(Buffer().write(ByteArray(10_000_000))).build())
        assertEquals(10_000_000, client().get("https://$WIKI/a.jpg").use { it.body.bytes().size })
    }

    @Test
    fun `sends nothing about the reader`() {
        val client = client()
        server.answer(200, "one", "Set-Cookie" to "id=reader-1; Max-Age=999999")
        server.answer(200, "two")
        client.get("https://$WIKI/a.jpg").close()
        client.newCall(Request.Builder().url("https://$WIKI/b.jpg").header("Referer", "https://$WIKI/scp-173").header("Cookie", "a=b").build())
            .execute().close()
        server.takeRequest()
        val sent = server.takeRequest().headers.names().filterNot { it.startsWith(":") }.map { it.lowercase() }
        assertEquals(setOf("accept-encoding", "user-agent"), sent.toSet() - setOf("host", "connection"))
    }

    @Test
    fun `leaves the wiki alone when it says so`() {
        val client = client()
        server.answer(429, "", "Retry-After" to "60")
        assertEquals(429, client.get("https://$WIKI/a.jpg").use { it.code })
        now = 59_000
        refused("https://$WIKI/a.jpg", client)
        assertEquals(1, server.requestCount)
        now = 60_000
        server.answer(body = "picture")
        assertEquals(200, client.get("https://$WIKI/a.jpg").use { it.code })
    }

    @Test
    fun `a forward from elsewhere doesn't get around the pause`() {
        val client = client()
        server.answer(429, "", "Retry-After" to "60")
        client.get("https://$WIKI/a.jpg").close()
        forward("https://$WIKI/a.jpg")
        refused("https://$OTHER/a.jpg", client)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `asks for two pictures at a time`() {
        val busy = AtomicInteger()
        val most = AtomicInteger()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                most.accumulateAndGet(busy.incrementAndGet(), ::maxOf)
                Thread.sleep(60)
                busy.decrementAndGet()
                return MockResponse.Builder().body("picture").build()
            }
        }
        val done = CountDownLatch(8)
        val client = client()
        repeat(8) {
            client.newCall(Request.Builder().url("https://$WIKI/$it.jpg").build()).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) = Unit
                override fun onResponse(call: Call, response: Response) = response.close().also { done.countDown() }
            })
        }
        assertTrue(done.await(10, TimeUnit.SECONDS))
        assertEquals(2, most.get())
    }

    @Test
    fun `waiting pictures don't hold up a page`() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                MockResponse.Builder().headersDelay(20, TimeUnit.SECONDS).build()
        }
        val pictures = client()
        val waiting = List(4) { pictures.newCall(Request.Builder().url("https://$WIKI/$it.jpg").build()) }
        waiting.forEach {
            it.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) = Unit
                override fun onResponse(call: Call, response: Response) = response.close()
            })
        }
        MockWebServer().use { wiki ->
            wiki.start()
            wiki.answer(body = "page")
            val pages = WikiClient(wikiHttp("1", encryptedOnly = false), WikiBase(wiki.url("/").toString())) { now }
            assertEquals(PageResult.Page("scp-173", "page"), runBlocking { withTimeout(5_000) { pages.page("scp-173") } })
        }
        waiting.forEach(Call::cancel)
    }

    @Test
    fun `test builds get the wiki's pictures from the stand-in, and only those`() {
        MockWebServer().use { standIn ->
            standIn.start()
            standIn.answer(body = "stand-in")
            val client = pictureHttp("1", { now }, standIn = standIn.url("/").toString().toHttpUrl())
            assertEquals("stand-in", client.get("https://$WIKI/local--files/a.jpg").use { it.body.string() })
            assertEquals("/local--files/a.jpg", standIn.takeRequest().url.encodedPath)
        }
    }

    private companion object {
        const val WIKI = "scp-wiki.wdfiles.com"
        const val OTHER = "i.example.org"
        const val PUBLIC = "93.184.216.34"
    }
}
