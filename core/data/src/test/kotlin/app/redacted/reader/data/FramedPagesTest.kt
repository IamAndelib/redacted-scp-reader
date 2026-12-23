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

/** What stands in the authors' own frames: found when the page is fetched, and kept with it. */
class FramedPagesTest {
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
                // As the wiki does: what stands in a frame is on the server of its files.
                val html = pages[path]
                val answer = MockResponse.Builder()
                return when {
                    path == FRAME -> answer.code(302).setHeader("Location", STORED)
                    html == null -> answer.code(500)
                    else -> answer.body(html).setHeader("Content-Type", "text/html")
                }.build()
            }
        }
        wiki.start()
        pages["/scp-173"] = withFrame
        pages[STORED] = player
    }

    @After
    fun stop() = wiki.close()

    private val withFrame = completePage("SCP-173").replace("</p>", """</p><iframe src="$FRAME"></iframe>""")
    private val player = """<html><body><audio controls><source src="https://sounds.example.org/hum.mp3"></audio></body></html>"""

    /** As after a restart. Each has its own connection, so none waits after another's error. */
    private fun repository(address: String = wiki.url("/").toString()) = ArticleRepository(ShippedFacts { "" }, KeptPages({ File(phone.root, "pages") }, { now }), { now }) {
        WikiClient(wikiHttp("1", encryptedOnly = false), WikiBase(address)) { 0L }
    }

    private val kept get() = KeptPages({ File(phone.root, "pages") }, { now })

    private fun offline() = repository("http://no-such-host.invalid/")

    private suspend fun ArticleSource.ready() = open("scp-173") as ArticleResult.Ready

    private val ArticleResult.Ready.sounds get() = article.blocks.filterIsInstance<Block.Sound>().map { it.url }

    private val hum = listOf("https://sounds.example.org/hum.mp3")

    /** Opens the file and waits for its sounds, as the reader does. */
    private suspend fun ArticleSource.withFrames() = ready().let { opened -> withFrames("scp-173")?.let { opened.copy(article = it) } ?: opened }

    @Test
    fun `the words come first, the sound when the wiki gives it, and from then on also without the wiki`() = runBlocking {
        val articles = repository()
        assertEquals(emptyList<String>(), articles.ready().sounds)
        assertEquals("the words don't wait", listOf("/scp-173"), asked)
        assertEquals(hum, articles.withFrames().sounds)
        assertEquals(listOf("/scp-173", FRAME, STORED), asked)
        assertEquals("opened again", hum, articles.ready().sounds)
        assertEquals(hum, offline().ready().sounds)
    }

    @Test
    fun `the file is the same row for row, so the reader stays where they are`() = runBlocking {
        val articles = repository()
        val opened = articles.ready().article.blocks
        val after = articles.withFrames().article.blocks
        assertEquals(opened.size, after.size)
        assertEquals(opened.filter { it !is Block.Unsupported }, after.filter { it !is Block.Sound })
    }

    @Test
    fun `a sound that didn't come is asked for again the next time, without a false change`() = runBlocking {
        pages -= STORED
        val file = repository().withFrames()
        assertEquals(emptyList<String>(), file.sounds)
        assertTrue("It hums." in file.article.blocks.plainText())
        pages[STORED] = player
        val time = kept.read("scp-173")!!.time
        now += DAY
        val later = repository()
        assertEquals(hum, later.withFrames().sounds)
        assertEquals("the text is as old as it was", time, kept.read("scp-173")!!.time)
        later.refresh("scp-173")
        assertEquals(hum, offline().ready().sounds)
        assertFalse("the text is the same", offline().ready().revised)
    }

    @Test
    fun `a sound that is known is not asked for again, nor lost`() = runBlocking {
        repository().withFrames()
        now += DAY
        asked.clear()
        repository().apply { withFrames() }.refresh("scp-173")
        assertEquals(listOf("/scp-173"), asked)
        assertEquals(hum, offline().ready().sounds)
        assertFalse(offline().ready().revised)
    }

    @Test
    fun `a frame to read gives its words, in the same row, and also without the wiki`() = runBlocking {
        pages[STORED] = "<html><body><p>The lamp answers.</p><p>It hums back.</p></body></html>"
        val articles = repository()
        val opened = articles.ready().article.blocks
        val after = articles.withFrames().article.blocks
        assertEquals(opened.size, after.size)
        assertTrue("It hums back." in after.plainText())
        assertTrue("It hums back." in offline().ready().article.blocks.plainText())
    }

    @Test
    fun `a frame that holds something else is looked into once`() = runBlocking {
        pages[STORED] = "<html><body><p>The lamp answers.</p></body></html>"
        repeat(2) { assertEquals(emptyList<String>(), repository().withFrames().sounds) }
        assertEquals(listOf("/scp-173", FRAME, STORED), asked)
    }

    private companion object {
        const val DAY = 24 * 60 * 60 * 1000L
        const val FRAME = "/scp-173/html/63d4a27-42509"
        const val STORED = "/local--html/scp-173/63d4a27-42509/wiki.example.org/"
    }
}
