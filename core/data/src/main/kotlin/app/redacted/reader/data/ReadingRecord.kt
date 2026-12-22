package app.redacted.reader.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.ReadingMark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** How the reader looks at the archive. */
enum class ArchiveView { FOLDERS, TABLE, LIST }

/** The files opened on this phone: the [last] ones, newest first, and every one with the class its page gave it. */
data class Opened(val last: List<String> = emptyList(), val classes: Map<String, ObjectClass?> = emptyMap())

/** What the reader opened and searched for. It never leaves the phone. */
interface ReadingRecord {
    val opened: Flow<Opened>

    /** The last queries that led to a file, newest first. */
    val queries: Flow<List<String>>
    val view: Flow<ArchiveView>

    /** Every opened file with its time and how far it was read, newest first. It changes while a file is read. */
    val log: Flow<List<LogEntry>>

    suspend fun open(slug: String, objectClass: ObjectClass?)

    suspend fun asked(query: String)

    suspend fun forget(query: String)

    suspend fun forgetQueries()

    /** Where the reader stopped in a file. Null before they read in it, and once they finished it. */
    suspend fun mark(slug: String): ReadingMark?

    /** The reader is this far in a file that is on the record, at [mark]; null when they finished it. */
    suspend fun read(slug: String, progress: Progress, mark: ReadingMark?)

    /** No file was ever opened, as far as the app knows, and no place in one is left. */
    suspend fun forgetOpened()

    suspend fun show(view: ArchiveView)
}

/** Outside what Android copies to other phones and to the reader's account. */
internal fun recordFile(noBackup: File): File = File(noBackup, "reading_record.preferences_pb")

/** [clock] is the time of day in milliseconds. */
internal class SavedRecord(private val store: DataStore<Preferences>, private val marks: KeptMarks, private val clock: () -> Long) :
    ReadingRecord {
    /** A file's place and the log change together: none is noted while the log is being cleared. */
    private val places = Mutex()
    private val saved = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    override val log: Flow<List<LogEntry>> = saved.map { it.lines(OPENED) }.distinctUntilChanged().map { it.map(::logEntry) }
        // Every file ever opened is on it, and it changes while the reader scrolls.
        .flowOn(Dispatchers.Default)

    /** The same while a file is only read on: the archive's screens look no different then. */
    override val opened: Flow<Opened> = log.map { files ->
        Opened(files.take(LAST).map { it.slug }, files.associate { it.slug to it.objectClass })
    }.distinctUntilChanged()
    override val queries: Flow<List<String>> = saved.map { it.lines(QUERIES) }.distinctUntilChanged()

    /** A view this version doesn't know falls back to the folders. */
    override val view: Flow<ArchiveView> =
        saved.map { all -> ArchiveView.entries.find { it.name == all[VIEW] } ?: ArchiveView.FOLDERS }.distinctUntilChanged()

    override suspend fun open(slug: String, objectClass: ObjectClass?) {
        write { all ->
            val (before, others) = all.lines(OPENED).partition { it.isOf(slug) }
            val entry = LogEntry(slug, objectClass, clock(), before.firstOrNull()?.let { logEntry(it).progress })
            all[OPENED] = (listOf(entry.line()) + others).joinToString("\n")
        }
    }

    override suspend fun mark(slug: String): ReadingMark? = withContext(Dispatchers.IO) { marks.read(slug) }

    override suspend fun read(slug: String, progress: Progress, mark: ReadingMark?): Unit = places.withLock {
        // Not on the record any more: the reader cleared it while this was on its way.
        val entry = log.first().find { it.slug == slug } ?: return
        withContext(Dispatchers.IO) { marks.write(slug, mark) }
        // Every file ever opened is on this list: it is written again only when it says something else.
        if (entry.progress == progress) return
        write { all ->
            all[OPENED] = all.lines(OPENED).joinToString("\n") { if (it.isOf(slug)) logEntry(it).copy(progress = progress).line() else it }
        }
    }

    override suspend fun asked(query: String) {
        val line = query.replace(Spaces, " ").trim()
        if (line.isEmpty()) return
        change { queries -> (listOf(line) + queries.filterNot { it.equals(line, ignoreCase = true) }).take(MOST_QUERIES) }
    }

    override suspend fun forget(query: String) = change { it - query }

    override suspend fun forgetQueries() = change { emptyList() }

    /** All of it or nothing, also when the reader leaves at once: a place alone would offer to go on in a forgotten file. */
    override suspend fun forgetOpened() = withContext(NonCancellable) {
        places.withLock {
            if (write { it -= OPENED }) withContext(Dispatchers.IO) { marks.forgetAll() }
        }
    }

    override suspend fun show(view: ArchiveView) {
        write { it[VIEW] = view.name }
    }

    private suspend fun change(queries: (List<String>) -> List<String>) {
        write { it[QUERIES] = queries(it.lines(QUERIES)).joinToString("\n") }
    }

    /** False on a full phone. Then nothing is noted: what the reader is doing matters more. */
    private suspend fun write(change: (MutablePreferences) -> Unit): Boolean = try {
        store.edit { change(it) }
        true
    } catch (_: IOException) {
        // Tried again with the next file or query.
        false
    }

    private companion object {
        val OPENED = stringPreferencesKey("opened")
        val QUERIES = stringPreferencesKey("queries")
        val VIEW = stringPreferencesKey("view")
        const val LAST = 40
        const val MOST_QUERIES = 10
    }
}

private fun Preferences.lines(key: Preferences.Key<String>) = this[key].orEmpty().lines().filter { it.isNotBlank() }

/** Whether this line of the log is about [slug]. */
private fun String.isOf(slug: String) = substringBefore('\t') == slug
