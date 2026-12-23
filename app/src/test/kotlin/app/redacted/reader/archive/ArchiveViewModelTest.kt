package app.redacted.reader.archive

import app.redacted.reader.data.Opened
import app.redacted.reader.data.ShippedFacts
import app.redacted.reader.query.FakeRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ArchiveViewModelTest {
    private val time = TestCoroutineScheduler()
    private val record = FakeRecord()

    @Before
    fun start() = Dispatchers.setMain(UnconfinedTestDispatcher(time))

    @After
    fun stop() = Dispatchers.resetMain()

    @Test
    fun `after a long read the archive knows the file before it is drawn again`() = runBlocking {
        val model = ArchiveViewModel(StackSource(NoLists, NoProposals, record, ShippedFacts()), record)
        // The screen looks, a file covers it, and a minute goes by.
        model.state.filterNotNull().first()
        time.advanceTimeBy(60_000)
        record.open("scp-173", null)
        val end = System.nanoTime() + 5_000_000_000
        while (model.state.value?.stacks?.last?.isEmpty() == true && System.nanoTime() < end) Thread.sleep(5)
        assertEquals(listOf("scp-173"), model.state.value?.stacks?.last?.map { it.slug })
    }

    @Test
    fun `the way back comes only once the opened files are forgotten`() = runBlocking {
        val model = ArchiveViewModel(StackSource(NoLists, NoProposals, record, ShippedFacts()), record)
        record.open("scp-173", null)
        var left: Opened? = null
        model.forgetOpened { left = record.opened.value }
        time.advanceUntilIdle()
        assertEquals(Opened(), left)
    }
}
