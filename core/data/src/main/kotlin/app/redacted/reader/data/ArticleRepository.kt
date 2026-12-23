package app.redacted.reader.data

import app.redacted.reader.model.Article
import app.redacted.reader.model.ArticleFlag
import app.redacted.reader.parser.PartedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

sealed interface ArticleResult {
    /** [revised] says that the text changed since the reader last opened it. [version] is another for every other page the wiki sent. */
    data class Ready(val article: Article, val revised: Boolean = false, val version: Int = 0) : ArticleResult

    data object NotFound : ArticleResult

    data object Offline : ArticleResult

    data object Failed : ArticleResult
}

/** Where the reading page gets its articles. */
fun interface ArticleSource {
    /** From the phone if it is there, else from the wiki. */
    suspend fun open(slug: String): ArticleResult

    /**
     * The reader opened the file: brings a newer text if there is one, for the next time. When the wiki doesn't give
     * the page, the time the text on the phone is from, in milliseconds.
     */
    suspend fun refresh(slug: String): Long? = null

    /**
     * The opened file with the sounds that its pages play in frames, once the wiki gave them: that takes longer than the
     * words, which don't wait for it. Row for row the same file. Null when there is nothing new.
     */
    suspend fun withSounds(slug: String): Article? = null
}

/** A file as its pages came: the first, then those of its later parts. */
private class PagedFile(val slug: String, private val file: PartedFile, val pages: MutableList<String>) {
    val next: Int? get() = file.next
    val article: Article by lazy { file.article() }

    suspend fun add(html: String): Boolean = withContext(Dispatchers.Default) { file.add(html) }.also { if (it) pages += html }

    /** Asks for the parts that follow, one after another: each says whether there is another. */
    suspend fun bringParts(ask: suspend (part: Int) -> PageResult) {
        do {
            val page = next?.let { ask(it) } as? PageResult.Page
        } while (page != null && add(page.html))
    }
}

/** A [file] that is being opened, or the [problem] with its first page. */
private class Begun(val file: PagedFile?, val problem: ArticleResult = ArticleResult.Failed)

/** The wiki's page differs with every vote. What counts is what is read. */
private fun Article.readsAs(other: Article) = title == other.title && blocks == other.blocks

/** Naming the author is a condition of using the text, also when the page forgets to. */
private fun Article.named(facts: ShippedFacts) = if (credits.isEmpty()) copy(credits = facts.authorsOf(slug)) else this

/** The wiki's articles, kept on the phone once they were opened. The last ones stay in memory, ready to show. */
internal class ArticleRepository(
    private val facts: ShippedFacts,
    private val pages: KeptPages,
    private val clock: () -> Long,
    /** How long a file that is opened waits for its later parts. What didn't come by then is missing until the next time. */
    private val patience: Duration = 15.seconds,
    connect: () -> WikiClient,
) : ArticleSource {
    /** Preparing encryption takes long enough to make the screen stutter, so the first use is in the background. */
    private val wiki by lazy(connect)

    /** The wiki is asked for one page at a time. A quiet refresh waits in a line of its own, never before a file that is opened. */
    private val opening = Mutex()
    private val refreshing = Mutex()
    private val recent = Recent()
    private val sounds = FramedSounds { frame -> withContext(Dispatchers.IO) { wiki }.frame(frame) }

    override suspend fun open(slug: String): ArticleResult =
        onPhone(slug) ?: begin(slug).run { file?.let { completed(slug, it) } ?: problem }

    /** The file with what the phone has of it, else its first page from the wiki. */
    private suspend fun begin(slug: String): Begun = opening.withLock {
        // It can have come while this one waited.
        kept(slug)?.let { Begun(it) } ?: when (val page = ask(slug)) {
            is PageResult.Page -> Begun(read(page.slug, listOf(page.html))?.also { keep(slug, it) })
            PageResult.NotFound -> Begun(null, ArticleResult.NotFound)
            PageResult.Offline -> Begun(null, ArticleResult.Offline)
            PageResult.Failed -> Begun(null)
        }
    }

    private suspend fun completed(slug: String, file: PagedFile): ArticleResult.Ready {
        val before = file.pages.size
        withTimeoutOrNull(patience) { file.bringParts { opening.withLock { ask(file.slug, it) } } }
        if (file.pages.size > before) keep(slug, file)
        return ready(slug, file)
    }

    override suspend fun refresh(slug: String): Long? = refreshing.withLock {
        val kept = withContext(Dispatchers.IO) { pages.read(slug)?.also { pages.markRevised(it.slug, false) } } ?: return null
        // A time in the future is from a clock that was wrong.
        if (clock() - kept.time in 0 until FRESH) return null
        val before = listOf(kept.html) + kept.parts
        before.forEach(sounds::learn)
        val page = ask(slug) as? PageResult.Page ?: return kept.time
        val new = read(page.slug, listOf(page.html)) ?: return kept.time
        new.bringParts { ask(new.slug, it) }
        val old = read(kept.slug, before.map(sounds::fill))
        // A newer text with a part missing is worth less than an older one that is whole.
        if (new.next != null && old != null && old.next == null) return kept.time
        // Also when the reader leaves the file now: a text that is newer always says so.
        withContext(NonCancellable) {
            // Without room for it the old text stays, here as after a restart, and is asked about again.
            if (!keep(slug, new)) return@withContext
            val changed = old != null && old.next == null && !new.article.readsAs(old.article)
            if (changed) withContext(Dispatchers.IO) { pages.markRevised(new.slug, true) }
            ready(slug, new)
        }
        null
    }

    override suspend fun withSounds(slug: String): Article? {
        val kept = withContext(Dispatchers.IO) { pages.read(slug) } ?: return null
        val before = listOf(kept.html) + kept.parts
        val html = before.map { sounds.bring(it) }
        if (html == before || !withContext(Dispatchers.IO) { pages.complete(kept, html.first(), html.drop(1)) }) return null
        return read(kept.slug, html)?.let { ready(slug, it).article }
    }

    /** The file if it is whole. One with a part missing has to ask the wiki first. */
    private suspend fun onPhone(slug: String): ArticleResult.Ready? {
        val ready = recent[slug] ?: kept(slug)?.takeIf { it.next == null }?.let { ready(slug, it) }
        return ready?.takeIf { ArticleFlag.PARTIAL !in it.article.flags }
            ?.copy(revised = withContext(Dispatchers.IO) { pages.isRevised(ready.article.slug) })
    }

    private suspend fun kept(slug: String): PagedFile? {
        val kept = withContext(Dispatchers.IO) { pages.read(slug) } ?: return null
        return read(kept.slug, listOf(kept.html) + kept.parts)
    }

    private suspend fun ask(slug: String, part: Int = 0): PageResult {
        val wiki = withContext(Dispatchers.IO) { wiki }
        return when (val page = wiki.page(slug, part)) {
            is PageResult.Page -> page.copy(html = sounds.fill(page.html))
            else -> page
        }
    }

    private suspend fun keep(asked: String, file: PagedFile): Boolean =
        withContext(Dispatchers.IO) { pages.write(asked, file.slug, file.pages.first(), file.pages.drop(1)) }

    /** Null when the first of the [pages] isn't complete. */
    private suspend fun read(slug: String, pages: List<String>): PagedFile? = withContext(Dispatchers.Default) {
        PartedFile.start(pages.first(), slug)?.let { PagedFile(slug, it, mutableListOf(pages.first())) }
    }?.also { file -> pages.drop(1).takeWhile { file.next != null && file.add(it) } }

    private suspend fun ready(asked: String, file: PagedFile): ArticleResult.Ready = withContext(Dispatchers.Default) {
        ArticleResult.Ready(file.article.named(facts), version = file.pages.hashCode())
    }.also { recent.add(asked, it) }

    private companion object {
        const val FRESH = 60 * 60 * 1000L
    }
}

/** The last articles, under every address they were asked for. */
private class Recent {
    private val articles = object : LinkedHashMap<String, ArticleResult.Ready>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, ArticleResult.Ready>) = size > KEPT
    }

    /** Where the wiki forwards to, such as `scp-4000` to `taboo`. */
    private val forwards = mutableMapOf<String, String>()

    @Synchronized
    operator fun get(slug: String): ArticleResult.Ready? = articles[forwards[slug] ?: slug]

    @Synchronized
    fun add(asked: String, ready: ArticleResult.Ready) {
        val slug = ready.article.slug
        articles[slug] = ready
        if (asked != slug) forwards[asked] = slug else forwards -= asked
    }

    private companion object {
        const val KEPT = 10
    }
}
