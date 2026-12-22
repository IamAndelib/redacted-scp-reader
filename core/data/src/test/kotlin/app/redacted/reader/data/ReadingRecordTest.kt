package app.redacted.reader.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.redacted.reader.model.ObjectClass
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class ReadingRecordTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.store() = settingsStore(backgroundScope) { recordFile(folder.root) }

    @Test
    fun `starts empty, with folders`() = runTest {
        val record = SavedRecord(store())
        assertEquals(Opened(), record.opened.first())
        assertEquals(emptyList<String>(), record.queries.first())
        assertEquals(ArchiveView.FOLDERS, record.view.first())
    }

    @Test
    fun `the newest opened is first, and no file is there twice`() = runTest {
        val record = SavedRecord(store())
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
        val record = SavedRecord(store())
        (1..50).forEach { record.open("scp-$it", ObjectClass.SAFE) }
        val opened = record.opened.first()
        assertEquals((50 downTo 11).map { "scp-$it" }, opened.last)
        assertEquals(50, opened.classes.size)
    }

    @Test
    fun `ten queries at most, the newest first, each once`() = runTest {
        val record = SavedRecord(store())
        (1..12).forEach { record.asked("word $it") }
        record.asked("  Word 5 ")
        assertEquals(listOf("Word 5") + listOf(12, 11, 10, 9, 8, 7, 6, 4, 3).map { "word $it" }, record.queries.first())
    }

    @Test
    fun `queries are forgotten one by one or all`() = runTest {
        val record = SavedRecord(store())
        listOf("lamp", "two\nlines", "", "boat").forEach { record.asked(it) }
        assertEquals(listOf("boat", "two lines", "lamp"), record.queries.first())
        record.forget("two lines")
        assertEquals(listOf("boat", "lamp"), record.queries.first())
        record.forgetQueries()
        assertEquals(emptyList<String>(), record.queries.first())
    }

    @Test
    fun `the chosen view is kept`() = runTest {
        val record = SavedRecord(store())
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
        val record = SavedRecord(store)
        assertEquals(ArchiveView.FOLDERS, record.view.first())
        assertEquals(Opened(listOf("scp-002", "scp-003"), mapOf("scp-002" to null, "scp-003" to null)), record.opened.first())
    }

    @Test
    fun `starts over when the file is damaged`() = runTest {
        recordFile(folder.root).writeBytes(ByteArray(64) { 0xFF.toByte() })
        val record = SavedRecord(store())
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
        val record = SavedRecord(full)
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
        val record = SavedRecord(store())
        record.open("scp-002", ObjectClass.SAFE)
        record.asked("lamp")
        record.show(ArchiveView.TABLE)
        record.forgetOpened()
        assertEquals(Opened(), record.opened.first())
        assertEquals(listOf("lamp"), record.queries.first())
        assertEquals(ArchiveView.TABLE, record.view.first())
    }
}
