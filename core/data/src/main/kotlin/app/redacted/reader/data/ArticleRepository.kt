package app.redacted.reader.data

import app.redacted.reader.model.Article
import app.redacted.reader.parser.WikiPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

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
}

/** The wiki's articles, kept on the phone once they were opened. The last ones stay in memory, ready to show. */
internal class ArticleRepository(
    private val facts: ShippedFacts,
    private val pages: KeptPages,
    private val clock: () -> Long,
    connect: () -> WikiClient,
) : ArticleSource {
    /** Preparing encryption takes long enough to make the screen stutter, so the first use is in the background. */
    private val wiki by lazy(connect)
    private val converter = WikiPage()

    /** The wiki is asked for one page at a time. A quiet refresh waits in a line of its own, never before a file that is opened. */
    private val opening = Mutex()
    private val refreshing = Mutex()
    private val recent = Recent()

    override suspend fun open(slug: String): ArticleResult = onPhone(slug) ?: opening.withLock {
        // It can have come while this one waited.
        onPhone(slug) ?: when (val page = ask(slug)) {
            is PageResult.Page -> converted(page.slug, page.html)?.let {
                recent.add(slug, it)
                keep(slug, page)
                it
            } ?: ArticleResult.Failed

            PageResult.NotFound -> ArticleResult.NotFound

            PageResult.Offline -> ArticleResult.Offline

            PageResult.Failed -> ArticleResult.Failed
        }
    }

    override suspend fun refresh(slug: String): Long? = refreshing.withLock {
        val kept = withContext(Dispatchers.IO) { pages.read(slug)?.also { pages.markRevised(it.slug, false) } } ?: return null
        // A time in the future is from a clock that was wrong.
        if (clock() - kept.time in 0 until FRESH) return null
        val page = ask(slug) as? PageResult.Page ?: return kept.time
        val new = converted(page.slug, page.html) ?: return kept.time
        val old = recent[slug] ?: converted(kept.slug, kept.html)
        // Also when the reader leaves the file now: a text that is newer always says so.
        withContext(NonCancellable) {
            // Without room for it the old text stays, here as after a restart, and is asked about again.
            if (!keep(slug, page)) return@withContext
            if (old != null && !new.article.readsAs(old.article)) withContext(Dispatchers.IO) { pages.markRevised(page.slug, true) }
            recent.add(slug, new)
        }
        null
    }

    private suspend fun onPhone(slug: String): ArticleResult.Ready? {
        val ready = recent[slug] ?: withContext(Dispatchers.IO) { pages.read(slug) }?.let { page ->
            converted(page.slug, page.html)?.also { recent.add(slug, it) }
        } ?: return null
        return ready.copy(revised = withContext(Dispatchers.IO) { pages.isRevised(ready.article.slug) })
    }

    private suspend fun ask(slug: String) = withContext(Dispatchers.IO) { wiki }.page(slug)

    private suspend fun keep(asked: String, page: PageResult.Page): Boolean =
        withContext(Dispatchers.IO) { pages.write(asked, page.slug, page.html) }

    private suspend fun converted(slug: String, html: String): ArticleResult.Ready? = withContext(Dispatchers.Default) {
        converter.article(html, slug)?.let { ArticleResult.Ready(it.named(), version = html.hashCode()) }
    }

    /** Naming the author is a condition of using the text, also when the page forgets to. */
    private fun Article.named() = if (credits.isEmpty()) copy(credits = facts.authorsOf(slug)) else this

    /** The wiki's page differs with every vote. What counts is what is read. */
    private fun Article.readsAs(other: Article) = title == other.title && blocks == other.blocks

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
