package app.redacted.reader.data

import app.redacted.reader.model.Block
import app.redacted.reader.model.plainText
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Sounds that a page plays in a frame: found when the page is fetched, and kept with it. */
class FramedSoundsTest {
    private val wiki = MockWebServer()
    private var now = System.currentTimeMillis()

    @get:Rule
    val phone = TemporaryFolder()

    /** What the wiki has, by path; a path that isn't here answers with an error. */
    private val pages = mutableMapOf<String, String>()
    private val asked = mutableListOf<String>()

    @Before
    fun start() {
        wiki.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.url.encodedPath
                synchronized(asked) { asked += path }
                val html = pages[path] ?: return MockResponse.Builder().code(500).build()
                return MockResponse.Builder().body(html).setHeader("Content-Type", "text/html").build()
            }
        }
        wiki.start()
        pages["/scp-173"] = withFrame
        pages[FRAME] = player
    }

    @After
    fun stop() = wiki.close()

    private val withFrame = completePage("SCP-173").replace("</p>", """</p><iframe src="$FRAME"></iframe>""")
    private val player = """<html><body><audio controls><source src="https://sounds.example.org/hum.mp3"></audio></body></html>"""

    /** As after a restart. Each has its own connection, so none waits after another's error. */
    private fun repository(address: String = wiki.url("/").toString()) = ArticleRepository(ShippedFacts { "" }, KeptPages({ File(phone.root, "pages") }, { now }), { now }) {
        WikiClient(wikiHttp("1", encryptedOnly = false), WikiBase(address)) { 0L }
    }

    private fun offline() = repository("http://no-such-host.invalid/")

    private suspend fun ArticleSource.ready() = open("scp-173") as ArticleResult.Ready

    private val ArticleResult.Ready.sounds get() = article.blocks.filterIsInstance<Block.Sound>().map { it.url }

    private val hum = listOf("https://sounds.example.org/hum.mp3")

    @Test
    fun `a framed sound is part of the file, also without the wiki`() = runBlocking {
        assertEquals(hum, repository().ready().sounds)
        assertEquals(hum, offline().ready().sounds)
        assertEquals(listOf("/scp-173", FRAME), asked)
    }

    @Test
    fun `a frame that doesn't come leaves the file readable, and its sound comes later without a false change`() = runBlocking {
        pages -= FRAME
        val file = repository().ready()
        assertEquals(emptyList<String>(), file.sounds)
        assertTrue("It hums." in file.article.blocks.plainText())
        pages[FRAME] = player
        now += DAY
        repository().refresh("scp-173")
        assertEquals(hum, offline().ready().sounds)
        assertFalse("the text is the same", offline().ready().revised)
    }

    @Test
    fun `a page that was on the phone before has its sound at once, and is as old as it was`() = runBlocking {
        val kept = KeptPages({ File(phone.root, "pages") }, { now })
        kept.write("scp-173", "scp-173", withFrame)
        val time = kept.read("scp-173")!!.time
        now += DAY
        assertEquals(hum, repository().ready().sounds)
        assertEquals(listOf(FRAME), asked)
        assertEquals(time, kept.read("scp-173")!!.time)
        assertEquals(hum, offline().ready().sounds)
    }

    @Test
    fun `a sound that didn't come is asked for again when the file is opened again`() = runBlocking {
        pages -= FRAME
        val address = wiki.url("/").toString()
        repository(address).ready()
        pages[FRAME] = player
        assertEquals(hum, repository(address).ready().sounds)
    }

    @Test
    fun `a frame that holds something else is looked into once`() = runBlocking {
        pages[FRAME] = "<html><body><p>The lamp answers.</p></body></html>"
        repeat(2) { assertEquals(emptyList<String>(), repository().ready().sounds) }
        assertEquals(listOf("/scp-173", FRAME), asked)
    }

    @Test
    fun `a sound that is known is not asked for again, nor lost`() = runBlocking {
        repository().ready()
        pages -= FRAME
        now += DAY
        asked.clear()
        repository().refresh("scp-173")
        assertEquals(listOf("/scp-173"), asked)
        assertEquals(hum, offline().ready().sounds)
        assertFalse(offline().ready().revised)
    }

    private companion object {
        const val DAY = 24 * 60 * 60 * 1000L
        const val FRAME = "/scp-173/html/63d4a27-42509"
    }
}
