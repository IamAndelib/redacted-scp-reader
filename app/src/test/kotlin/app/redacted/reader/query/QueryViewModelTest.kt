package app.redacted.reader.query

import app.redacted.reader.archive.StackSource
import app.redacted.reader.data.ArchiveSource
import app.redacted.reader.data.ShippedFacts
import app.redacted.reader.model.ListedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
    private val lists = MutableStateFlow(emptyMap<Int, ListedFile>())
    private var refreshed = 0
    private val archive = object : ArchiveSource {
        override val files = lists

        override suspend fun refresh(first: Int) {
            refreshed++
        }
    }
    private val record = FakeRecord()
    private val model by lazy { QueryViewModel(archive, record, StackSource(archive, record, ShippedFacts())) }

    @Before
    fun start() = Dispatchers.setMain(UnconfinedTestDispatcher())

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
}
