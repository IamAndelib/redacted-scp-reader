package app.redacted.reader.query

import app.redacted.reader.archive.NoList
import app.redacted.reader.archive.stackSource
import app.redacted.reader.data.ArchiveSource
import app.redacted.reader.model.ListedFile
import app.redacted.reader.model.Proposal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QueryViewModelTest {
    private val time = TestCoroutineScheduler()
    private val lists = MutableStateFlow(emptyMap<Int, ListedFile>())
    private var refreshed = 0
    private val archive = object : ArchiveSource {
        override val files = lists

        override suspend fun refresh(first: Int) {
            refreshed++
        }
    }
    private val record = FakeRecord()
    private val proposals = NoList<Proposal>()
    private val jokes = NoList<ListedFile>()
    private val model by lazy { QueryViewModel(stackSource(record, archive, proposals, jokes), record) }

    @Before
    fun start() = Dispatchers.setMain(UnconfinedTestDispatcher(time))

    @After
    fun stop() = Dispatchers.resetMain()

    private fun state(ready: (QueryState) -> Boolean) = runBlocking { withTimeout(10_000) { model.state.filterNotNull().first(ready) } }

    @Test
    fun `titles are found as soon as their list is there`() {
        model.type("lamp")
        assertEquals(false, state { true }.hasTitles)
        lists.value = mapOf(17 to ListedFile(17, "Lamp"))
        assertEquals(listOf(17), state { it.files.isNotEmpty() }.files.map { it.number })
        assertEquals(1, refreshed)
    }

    @Test
    fun `a joke is found by its number and its words, a file of 001 by its words`() {
        jokes.entries.value = listOf(ListedFile(173, "The Orchard Sneezes", slug = "scp-173-j"))
        proposals.entries.value = listOf(Proposal("lamp-duty", "Lamp Duty", "Dr. Lamp", 0))
        model.type("173-j")
        assertEquals("The Orchard Sneezes", state { it.exact?.title == "The Orchard Sneezes" }.exact?.title)
        model.type("173")
        assertEquals(listOf("scp-173-j"), state { it.asked == "173" }.files.map { it.slug })
        model.type("sneezes")
        assertEquals(listOf("scp-173-j"), state { it.asked == "sneezes" }.files.map { it.slug })
        model.type("duty")
        assertEquals(listOf("lamp-duty" to 1), state { it.asked == "duty" }.files.map { it.slug to it.number })
    }

    @Test
    fun `a number is found without any list`() {
        model.type("173")
        assertEquals("scp-173", state { it.exact != null }.exact?.slug)
    }

    @Test
    fun `a query is kept once it led to a file`() {
        model.type("lamp")
        assertEquals(emptyList<String>(), record.queries.value)
        model.opened()
        assertEquals(listOf("lamp"), record.queries.value)
        model.forget("lamp")
        assertEquals(emptyList<String>(), record.queries.value)
    }

    @Test
    fun `after a long read the answer is still there, and up to date`() {
        model.type("lamp")
        state { true }
        time.advanceTimeBy(60_000)
        lists.value = mapOf(17 to ListedFile(17, "Lamp"))
        val end = System.nanoTime() + 5_000_000_000
        while (model.state.value?.files.isNullOrEmpty() && System.nanoTime() < end) Thread.sleep(5)
        assertEquals(listOf(17), model.state.value?.files?.map { it.number })
    }
}
