package app.redacted.reader.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.ReadingMark
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class ReadingRecordTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var now = 1_000L
    private val marks by lazy { KeptMarks { File(folder.root, "places") } }

    private fun record(store: DataStore<Preferences>) = SavedRecord(store, marks) { now }

    private fun TestScope.store() = settingsStore(backgroundScope) { recordFile(folder.root) }

    @Test
    fun `starts empty, with folders`() = runTest {
        val record = record(store())
        assertEquals(Opened(), record.opened.first())
        assertEquals(emptyList<String>(), record.queries.first())
        assertEquals(ArchiveView.FOLDERS, record.view.first())
    }

    @Test
    fun `the newest opened is first, and no file is there twice`() = runTest {
        val record = record(store())
        record.open("scp-002", ObjectClass.EUCLID)
        record.open("a-tale", null)
        record.open("scp-003", ObjectClass.SAFE)
        record.open("scp-002", ObjectClass.KETER)
        val opened = record.opened.first()
        assertEquals(listOf("scp-002", "scp-003", "a-tale"), opened.last)
        assertEquals(mapOf("scp-002" to ObjectClass.KETER, "scp-003" to ObjectClass.SAFE, "a-tale" to null), opened.classes)
    }

    @Test
    fun `forty in order, every one with its class`() = runTest {
        val record = record(store())
        (1..50).forEach { record.open("scp-$it", ObjectClass.SAFE) }
        val opened = record.opened.first()
        assertEquals((50 downTo 11).map { "scp-$it" }, opened.last)
        assertEquals(50, opened.classes.size)
    }

    @Test
    fun `ten queries at most, the newest first, each once`() = runTest {
        val record = record(store())
        (1..12).forEach { record.asked("word $it") }
        record.asked("  Word 5 ")
        assertEquals(listOf("Word 5") + listOf(12, 11, 10, 9, 8, 7, 6, 4, 3).map { "word $it" }, record.queries.first())
    }

    @Test
    fun `queries are forgotten one by one or all`() = runTest {
        val record = record(store())
        listOf("lamp", "two\nlines", "", "boat").forEach { record.asked(it) }
        assertEquals(listOf("boat", "two lines", "lamp"), record.queries.first())
        record.forget("two lines")
        assertEquals(listOf("boat", "lamp"), record.queries.first())
        record.forgetQueries()
        assertEquals(emptyList<String>(), record.queries.first())
    }

    @Test
    fun `the chosen view is kept`() = runTest {
        val record = record(store())
        record.show(ArchiveView.TABLE)
        assertEquals(ArchiveView.TABLE, record.view.first())
    }

    @Test
    fun `what another version saved doesn't break it`() = runTest {
        val store = store()
        store.edit {
            it[stringPreferencesKey("view")] = "HOLOGRAM"
            it[stringPreferencesKey("opened")] = "scp-002\tGLOWING\n\nscp-003"
        }
        val record = record(store)
        assertEquals(ArchiveView.FOLDERS, record.view.first())
        assertEquals(Opened(listOf("scp-002", "scp-003"), mapOf("scp-002" to null, "scp-003" to null)), record.opened.first())
    }

    @Test
    fun `starts over when the file is damaged`() = runTest {
        recordFile(folder.root).writeBytes(ByteArray(64) { 0xFF.toByte() })
        val record = record(store())
        assertEquals(Opened(), record.opened.first())
        record.open("scp-002", null)
        assertEquals(listOf("scp-002"), record.opened.first().last)
    }

    @Test
    fun `it lies in the folder it is given`() = assertTrue(recordFile(folder.root).startsWith(folder.root))

    @Test
    fun `a full phone forgets, but nothing stops`() = runTest {
        val full = object : DataStore<Preferences> {
            override val data = flowOf(emptyPreferences())

            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences = throw IOException("No space left")
        }
        val record = record(full)
        record.open("scp-002", null)
        record.asked("lamp")
        record.forget("lamp")
        record.forgetQueries()
        record.forgetOpened()
        record.show(ArchiveView.LIST)
        assertEquals(Opened(), record.opened.first())
    }

    @Test
    fun `the opened files are forgotten, the queries and the view stay`() = runTest {
        val record = record(store())
        record.open("scp-002", ObjectClass.SAFE)
        record.asked("lamp")
        record.show(ArchiveView.TABLE)
        record.forgetOpened()
        assertEquals(Opened(), record.opened.first())
        assertEquals(listOf("lamp"), record.queries.first())
        assertEquals(ArchiveView.TABLE, record.view.first())
    }

    private val stopped = ReadingMark(listOf(4), 0.5f, "the lamp burned until morning", 0.3f, 7)

    @Test
    fun `the log says when a file was opened and how far it was read`() = runTest {
        val record = record(store())
        record.open("scp-002", ObjectClass.EUCLID)
        record.read("scp-002", Progress(30, 4, "Log\tof\nthe lamp"), stopped)
        now = 2_000
        record.open("a-tale", null)
        val first = LogEntry("scp-002", ObjectClass.EUCLID, 1_000, Progress(30, 4, "Log of the lamp"))
        assertEquals(listOf(LogEntry("a-tale", null, 2_000), first), record.log.first())
        assertEquals(stopped, record.mark("scp-002"))
        assertNull(record.mark("a-tale"))
        now = 3_000
        // Opened again: a newer time, and still as far as before.
        record.open("scp-002", ObjectClass.EUCLID)
        assertEquals(first.copy(time = 3_000), record.log.first().first())
    }

    @Test
    fun `a finished file has no place to go on at`() = runTest {
        val record = record(store())
        record.open("scp-002", null)
        record.read("scp-002", Progress(30, 4), stopped)
        record.read("scp-002", Progress.Finished, null)
        assertNull(record.mark("scp-002"))
        assertEquals(true, record.log.first().single().progress?.isFinished)
    }

    @Test
    fun `reading on doesn't trouble who only asks what was opened`() = runTest {
        val record = record(store())
        record.open("scp-002", null)
        val seen = mutableListOf<Opened>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { record.opened.collect { seen += it } }
        record.opened.first()
        (1..5).forEach { record.read("scp-002", Progress(it * 10, 9 - it), stopped) }
        assertEquals(50, record.log.first().single().progress?.percent)
        assertEquals(1, seen.size)
    }

    @Test
    fun `clearing takes the places with it, and what was noted before the app knew times stays`() = runTest {
        val store = store()
        store.edit { it[stringPreferencesKey("opened")] = "scp-002\tEUCLID\na-tale\t" }
        val record = record(store)
        assertEquals(listOf(LogEntry("scp-002", ObjectClass.EUCLID), LogEntry("a-tale", null)), record.log.first())
        record.read("scp-002", Progress(30, 4), stopped)
        record.forgetOpened()
        assertEquals(emptyList<LogEntry>(), record.log.first())
        assertNull(record.mark("scp-002"))
    }

    @Test
    fun `a place that is noted after the log was cleared doesn't stay`() = runTest {
        val record = record(store())
        record.open("scp-002", null)
        record.forgetOpened()
        record.read("scp-002", Progress(30, 4), stopped)
        assertNull(record.mark("scp-002"))
    }

    @Test
    fun `clearing the log while a place is being noted leaves no place behind`() = runTest {
        val real = store()
        var between: suspend () -> Unit = {}
        // Something happens right after the log was read, before the place is written.
        val store = object : DataStore<Preferences> by real {
            override val data = real.data.onEach {
                between.also { between = {} }()
            }
        }
        val record = record(store)
        record.open("scp-002", null)
        var clearing: Job? = null
        between = {
            clearing = backgroundScope.launch(Dispatchers.IO) { record.forgetOpened() }
            // It either gets through now or waits for its turn.
            withContext(Dispatchers.IO) { withTimeoutOrNull(300) { clearing?.join() } }
        }
        record.read("scp-002", Progress(30, 4), stopped)
        clearing!!.join()
        assertNull(record.mark("scp-002"))
        assertEquals(emptyList<LogEntry>(), record.log.first())
    }

    /** [real], with something in the place of what is written once [change] is set. */
    private class Troubled(private val real: DataStore<Preferences>) : DataStore<Preferences> by real {
        var change: (suspend () -> Unit)? = null

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
            change?.invoke()
            return real.updateData(transform)
        }
    }

    @Test
    fun `leaving while the log is being cleared still clears it all`() = runTest {
        val store = Troubled(store())
        val record = record(store)
        record.open("scp-002", null)
        record.read("scp-002", Progress(30, 4), stopped)
        val clearing = launch(start = CoroutineStart.LAZY) { record.forgetOpened() }
        store.change = { clearing.cancel() }
        clearing.join()
        store.change = null
        assertEquals(emptyList<LogEntry>(), record.log.first())
        assertNull(record.mark("scp-002"))
    }

    @Test
    fun `a log that can't be cleared on a full phone keeps its places too`() = runTest {
        val store = Troubled(store())
        val record = record(store)
        record.open("scp-002", null)
        record.read("scp-002", Progress(30, 4), stopped)
        store.change = { throw IOException("full") }
        record.forgetOpened()
        assertEquals(1, record.log.first().size)
        assertEquals(stopped, record.mark("scp-002"))
    }

    @Test
    fun `how many pages were opened is kept, and an entry without them reads as before`() {
        val entry = LogEntry("scp-002", ObjectClass.EUCLID, 1_000, Progress(25, 3, "Lamps", PagesOpened(1, 4)))
        assertEquals(entry, logEntry(entry.line()))
        assertEquals(null, logEntry("scp-002\tEUCLID\t1000\t25\t3\tLamps").progress?.pages)
    }
}
