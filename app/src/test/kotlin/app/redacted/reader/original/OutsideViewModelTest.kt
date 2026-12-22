package app.redacted.reader.original

import app.redacted.reader.query.FakeRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OutsideViewModelTest {
    @Before
    fun start() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun stop() = Dispatchers.resetMain()

    @Test
    fun `a file of another wiki goes on the record, other pages don't`() {
        val record = FakeRecord()
        val model = OutsideViewModel(record)
        listOf("https://scp-int.wikidot.com/scp-aa-000", "https://creativecommons.org/licenses/by-sa/3.0", "https://scpwiki.com/scp-000").forEach(model::shown)
        assertEquals(listOf("scp-int.wikidot.com/scp-aa-000"), record.log.value.map { it.slug })
    }
}
