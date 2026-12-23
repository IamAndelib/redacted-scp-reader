package app.redacted.reader.data

import app.redacted.reader.model.ArticleFlag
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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Files the wiki gives in several parts, fetched, kept and opened as one. */
class FilesInPartsTest {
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
                if (path in slow) Thread.sleep(SLOW)
                val html = pages[path] ?: return MockResponse.Builder().code(500).build()
                return MockResponse.Builder().body(html).setHeader("Content-Type", "text/html").build()
            }
        }
        wiki.start()
        pages["/scp-173"] = page("It hums.", next = 1)
        pages["/scp-173/offset/1"] = page("Then the glass broke in the night.", next = 2)
        pages["/scp-173/offset/2"] = page("Nobody ever swept it up again.", next = null)
    }

    private val slow = mutableSetOf<String>()

    @After
    fun stop() = wiki.close()

    private fun page(words: String, next: Int?) = completePage("SCP-173")
        .replace("It hums.", words + next?.let { """ <a href="/scp-173/offset/$it">on</a>""" }.orEmpty())

    /** As after a restart. Each has its own connection, so none waits after another's error. */
    private fun repository(address: String = wiki.url("/").toString(), patience: Duration = 5.seconds) = ArticleRepository(ShippedFacts { "" }, KeptPages({ File(phone.root, "pages") }, { now }), { now }, patience) {
        WikiClient(wikiHttp("1", encryptedOnly = false), WikiBase(address)) { 0L }
    }

    private fun offline() = repository("http://no-such-host.invalid/")

    private suspend fun ArticleSource.ready() = open("scp-173") as ArticleResult.Ready

    private val ArticleResult.Ready.isWhole get() = ArticleFlag.PARTIAL !in article.flags
    private val ArticleResult.Ready.parts get() = article.blocks.filterIsInstance<Block.Part>()

    @Test
    fun `a file in parts opens as one, also without the wiki`() = runBlocking {
        for (source in listOf(repository(), offline())) {
            val file = source.ready()
            assertTrue("$source", file.isWhole)
            assertEquals(listOf(Block.Part(2, 3), Block.Part(3, 3)), file.parts)
            assertTrue("Nobody ever swept" in file.article.blocks.plainText())
        }
        assertEquals(listOf("/scp-173", "/scp-173/offset/1", "/scp-173/offset/2"), asked)
    }

    @Test
    fun `a part that doesn't come is missing, and is asked for alone the next time`() = runBlocking {
        val last = pages.remove("/scp-173/offset/2")!!
        val repository = repository()
        assertEquals(listOf(Block.Part(2, 3), Block.Part(3, 3, missing = true)), repository.ready().parts)
        assertFalse(offline().ready().isWhole)
        pages["/scp-173/offset/2"] = last
        asked.clear()
        val whole = repository().ready()
        assertTrue(whole.isWhole)
        assertEquals(listOf("/scp-173/offset/2"), asked)
        assertFalse("the wiki changed nothing", whole.revised)
        assertTrue(offline().ready().isWhole)
    }

    @Test
    fun `the first page doesn't wait long for the others`() = runBlocking {
        slow += "/scp-173/offset/1"
        val file = repository(patience = 0.3.seconds).ready()
        assertFalse(file.isWhole)
        assertTrue("It hums." in file.article.blocks.plainText())
    }

    @Test
    fun `a page only opened as a single one before gets its parts`() = runBlocking {
        KeptPages({ File(phone.root, "pages") }, { now }).write("scp-173", "scp-173", pages.getValue("/scp-173"))
        assertTrue(repository().ready().isWhole)
        assertEquals(listOf("/scp-173/offset/1", "/scp-173/offset/2"), asked)
    }

    @Test
    fun `a newer text without its last part never takes the place of a whole one`() = runBlocking {
        repository().ready()
        now += DAY
        pages["/scp-173"] = page("It sings.", next = 1)
        val last = pages.remove("/scp-173/offset/2")!!
        repository().refresh("scp-173")
        assertTrue("It hums." in offline().ready().article.blocks.plainText())
        pages["/scp-173/offset/2"] = last
        repository().refresh("scp-173")
        val new = offline().ready()
        assertTrue("It sings." in new.article.blocks.plainText())
        assertTrue(new.isWhole)
        assertTrue(new.revised)
    }

    @Test
    fun `a change in a later part is a change of the file`() = runBlocking {
        repository().ready()
        now += DAY
        pages["/scp-173/offset/2"] = page("Somebody swept it up at last.", next = null)
        repository().refresh("scp-173")
        assertTrue(offline().ready().revised)
    }

    private companion object {
        const val DAY = 24 * 60 * 60 * 1000L
        const val SLOW = 2_000L
    }
}
