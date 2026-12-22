package app.redacted.reader.data

import app.redacted.reader.model.ListedFile
import app.redacted.reader.model.SERIES
import app.redacted.reader.model.listFromJson
import app.redacted.reader.model.listToJson
import app.redacted.reader.parser.seriesList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** The wiki's lists of its numbered files, for the screens. */
interface ArchiveSource {
    /** By number. A number that isn't in here is unknown: its list hasn't come yet. */
    val files: StateFlow<Map<Int, ListedFile>>

    /** Brings the lists that are missing or older than a day, the one of the series [first] before the others. */
    suspend fun refresh(first: Int = 0)
}

/** The lists, kept in [folder] so that they are there without a connection. [clock] is the time of day in milliseconds. */
internal class ArchiveLists(folder: () -> File, private val clock: () -> Long, connect: () -> WikiClient) : ArchiveSource {
    private val folder by lazy { folder().apply { mkdirs() } }
    private val wiki by lazy(connect)
    private val lock = Mutex()
    private val known = MutableStateFlow(emptyMap<Int, ListedFile>())
    override val files: StateFlow<Map<Int, ListedFile>> = known.asStateFlow()

    /** The series the reader looks at now: a later caller can change it while the lists are coming. */
    @Volatile
    private var wanted = 0
    private var hasRead = false

    /** When a list last came, kept or not: one this version can't use isn't asked for at every visit. */
    private val answered = LongArray(SERIES) { NEVER }

    override suspend fun refresh(first: Int) {
        wanted = first
        lock.withLock {
            if (!hasRead) readKept()
            val missing = withContext(Dispatchers.IO) { (0 until SERIES).filterNot(::isFresh).toMutableSet() }
            while (missing.isNotEmpty()) {
                val series = if (wanted in missing) wanted else missing.first()
                missing -= series
                if (!fetch(series)) return
            }
        }
    }

    private suspend fun readKept() {
        val kept = withContext(Dispatchers.IO) { (0 until SERIES).flatMap { read(file(it)).orEmpty() } }
        show(kept)
        hasRead = true
    }

    /** Null, and the file gone, when there is nothing in it to use. */
    private fun read(file: File): List<ListedFile>? = try {
        file.takeIf { it.exists() }?.let { listFromJson(it.readText()) ?: null.also { _ -> file.delete() } }
    } catch (_: IOException) {
        null
    }

    /** A date in the future is from a clock that was wrong. */
    private fun isFresh(series: Int) = isToday(answered[series]) || file(series).run { exists() && isToday(lastModified()) }

    private fun isToday(time: Long) = time != NEVER && clock() - time in 0 until DAY

    /** False when the wiki can't be reached or wants to be left alone. */
    private suspend fun fetch(series: Int): Boolean {
        val page = withContext(Dispatchers.IO) { wiki }.page(if (series == 0) "scp-series" else "scp-series-${series + 1}")
        if (page !is PageResult.Page) return page == PageResult.NotFound
        answered[series] = clock()
        val files = withContext(Dispatchers.Default) { seriesList(page.html, series) }
        // A list that lost most of its numbers is an error page, or built in a way this version can't read.
        if (files.size >= FEWEST) {
            show(files)
            withContext(Dispatchers.IO) { keep(series, files) }
        }
        return true
    }

    private suspend fun show(files: List<ListedFile>) = withContext(Dispatchers.Default) {
        known.update { it + files.associateBy(ListedFile::number) }
    }

    /** Written beside the old one first, so that a phone that goes off halfway leaves a whole list. */
    private fun keep(series: Int, files: List<ListedFile>) {
        val new = File(folder, "$series.new")
        try {
            new.writeText(listToJson(files))
            if (new.renameTo(file(series))) file(series).setLastModified(clock()) else new.delete()
        } catch (_: IOException) {
            // A full phone: the lists are there until the app closes, and are fetched again next time.
            new.delete()
        }
    }

    private fun file(series: Int) = File(folder, "$series.json")

    private companion object {
        const val NEVER = -1L
        const val DAY = 24 * 60 * 60 * 1000L
        const val FEWEST = 900
    }
}
