package app.redacted.reader.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.redacted.reader.model.ObjectClass
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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

    suspend fun open(slug: String, objectClass: ObjectClass?)

    suspend fun asked(query: String)

    suspend fun forget(query: String)

    suspend fun forgetQueries()

    /** No file was ever opened, as far as the app knows. */
    suspend fun forgetOpened()

    suspend fun show(view: ArchiveView)
}

/** Outside what Android copies to other phones and to the reader's account. */
internal fun recordFile(noBackup: File): File = File(noBackup, "reading_record.preferences_pb")

internal class SavedRecord(private val store: DataStore<Preferences>) : ReadingRecord {
    private val saved = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    override val opened: Flow<Opened> = saved.map { it[OPENED].orEmpty() }.distinctUntilChanged().map(::readOpened)
    override val queries: Flow<List<String>> = saved.map { it.lines(QUERIES) }.distinctUntilChanged()

    /** A view this version doesn't know falls back to the folders. */
    override val view: Flow<ArchiveView> =
        saved.map { all -> ArchiveView.entries.find { it.name == all[VIEW] } ?: ArchiveView.FOLDERS }.distinctUntilChanged()

    override suspend fun open(slug: String, objectClass: ObjectClass?) {
        write { all ->
            val others = all.lines(OPENED).filterNot { it.substringBefore('\t') == slug }
            all[OPENED] = (listOf("$slug\t${objectClass?.name.orEmpty()}") + others).joinToString("\n")
        }
    }

    override suspend fun asked(query: String) {
        val line = query.replace(Spaces, " ").trim()
        if (line.isEmpty()) return
        change { queries -> (listOf(line) + queries.filterNot { it.equals(line, ignoreCase = true) }).take(MOST_QUERIES) }
    }

    override suspend fun forget(query: String) = change { it - query }

    override suspend fun forgetQueries() = change { emptyList() }

    override suspend fun forgetOpened() = write { it -= OPENED }

    override suspend fun show(view: ArchiveView) {
        write { it[VIEW] = view.name }
    }

    private suspend fun change(queries: (List<String>) -> List<String>) {
        write { it[QUERIES] = queries(it.lines(QUERIES)).joinToString("\n") }
    }

    /** On a full phone nothing is noted: what the reader is doing matters more. */
    private suspend fun write(change: (MutablePreferences) -> Unit) {
        try {
            store.edit { change(it) }
        } catch (_: IOException) {
            // Tried again with the next file or query.
        }
    }

    private fun Preferences.lines(key: Preferences.Key<String>) = this[key].orEmpty().lines().filter { it.isNotBlank() }

    private fun readOpened(text: String): Opened {
        val files = text.lines().filter { it.isNotBlank() }.map { it.substringBefore('\t') to it.substringAfter('\t', "") }
        return Opened(
            files.take(LAST).map { it.first },
            files.associate { (slug, name) ->
                slug to
                    ObjectClass.entries.find { it.name == name }
            },
        )
    }

    private companion object {
        val OPENED = stringPreferencesKey("opened")
        val QUERIES = stringPreferencesKey("queries")
        val VIEW = stringPreferencesKey("view")
        val Spaces = Regex("""\s+""")
        const val LAST = 40
        const val MOST_QUERIES = 10
    }
}
