package app.redacted.reader.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Whether a list is there to show, and why not. */
enum class ListAnswer { HERE, OFFLINE, FAILED }

/** A list of the wiki, for the screens. */
interface ListSource<T> {
    /** In the order they are shown. Empty until the list has come. */
    val entries: StateFlow<List<T>>

    /** Brings the list if it is missing or older than a day. */
    suspend fun refresh(): ListAnswer
}

private const val DAY = 24 * 60 * 60 * 1000L

/** Whether the wiki was asked at [time], less than a day before [now]. A date in the future is from a clock that was wrong. */
internal fun isToday(time: Long?, now: Long) = time != null && now - time in 0 until DAY

/** How a list of the type [T] is read from the wiki's [page], and written on the phone. Fewer than [fewest] is no list. */
internal class ListForm<T>(
    val page: String,
    val fewest: Int,
    val read: (html: String) -> List<T>,
    val toJson: (List<T>) -> String,
    val fromJson: (String) -> List<T>?,
)

/** One list of the wiki, kept in [file] so that it is there without a connection, and asked for again after a day. */
internal class KeptList<T>(private val form: ListForm<T>, file: () -> File, private val clock: () -> Long, connect: () -> WikiClient) :
    ListSource<T> {
    private val file by lazy { file().apply { parentFile?.mkdirs() } }
    private val wiki by lazy(connect)
    private val lock = Mutex()
    private val known = MutableStateFlow(emptyList<T>())
    override val entries: StateFlow<List<T>> = known.asStateFlow()

    /** When the wiki last answered, kept or not: a list this version can't use isn't asked for at every visit. */
    private var answered: Long? = null

    override suspend fun refresh(): ListAnswer = lock.withLock {
        if (known.value.isEmpty()) known.value = withContext(Dispatchers.IO) { kept() }
        val problem = if (withContext(Dispatchers.IO) { isFresh() }) ListAnswer.FAILED else fetch()
        if (known.value.isNotEmpty()) ListAnswer.HERE else problem
    }

    /** Empty, and the file gone, when there is nothing in it to use. */
    private fun kept(): List<T> = try {
        file.takeIf { it.exists() }?.let { form.fromJson(it.readText()) ?: null.also { _ -> file.delete() } }.orEmpty()
    } catch (_: IOException) {
        emptyList()
    }

    private fun isFresh() = isToday(answered, clock()) || file.run { exists() && isToday(lastModified(), clock()) }

    /** What to say if there is no list after this. */
    private suspend fun fetch(): ListAnswer {
        val page = withContext(Dispatchers.IO) { wiki }.page(form.page)
        if (page !is PageResult.Page) return if (page == PageResult.Offline) ListAnswer.OFFLINE else ListAnswer.FAILED
        val list = withContext(Dispatchers.Default) { form.read(page.html) }
        // One that lost most of its lines is an error page, or built in a way this version can't read.
        if (list.size >= form.fewest) {
            known.value = list
            withContext(Dispatchers.IO) { keep(list) }
            answered = clock()
        } else if (known.value.isNotEmpty()) {
            answered = clock()
        }
        return ListAnswer.FAILED
    }

    private fun keep(list: List<T>) {
        if (file.replaceSafely { it.write(form.toJson(list).toByteArray()) }) file.setLastModified(clock())
    }
}
