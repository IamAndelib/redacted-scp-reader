package app.redacted.reader.data

import app.redacted.reader.model.Article
import app.redacted.reader.parser.WikiPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface ArticleResult {
    data class Ready(val article: Article) : ArticleResult

    data object NotFound : ArticleResult

    data object Offline : ArticleResult

    data object Failed : ArticleResult
}

/** Where the reading page gets its articles. */
fun interface ArticleSource {
    suspend fun open(slug: String): ArticleResult
}

/** Articles from the wiki, one at a time. The last ones stay in memory, so going back doesn't load them again. */
internal class ArticleRepository(private val facts: ShippedFacts, connect: () -> WikiClient) : ArticleSource {
    /** Preparing encryption takes long enough to make the screen stutter, so the first use is in the background. */
    private val wiki by lazy(connect)
    private val converter = WikiPage()
    private val lock = Mutex()
    private val recent = object : LinkedHashMap<String, Article>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, Article>) = size > KEPT
    }

    /** Where the wiki forwards to, such as `scp-4000` to `taboo`. */
    private val forwards = mutableMapOf<String, String>()

    override suspend fun open(slug: String): ArticleResult = lock.withLock {
        recent[forwards[slug] ?: slug]?.let { return@withLock ArticleResult.Ready(it) }
        when (val page = withContext(Dispatchers.IO) { wiki }.page(slug)) {
            is PageResult.Page -> convert(slug, page)
            PageResult.NotFound -> ArticleResult.NotFound
            PageResult.Offline -> ArticleResult.Offline
            PageResult.Failed -> ArticleResult.Failed
        }
    }

    private suspend fun convert(asked: String, page: PageResult.Page): ArticleResult {
        val article = withContext(Dispatchers.Default) { converter.article(page.html, page.slug)?.named() }
            ?: return ArticleResult.Failed
        recent[page.slug] = article
        if (asked != page.slug) forwards[asked] = page.slug
        return ArticleResult.Ready(article)
    }

    /** Naming the author is a condition of using the text, also when the page forgets to. */
    private fun Article.named() = if (credits.isEmpty()) copy(credits = facts.authorsOf(slug)) else this

    private companion object {
        const val KEPT = 10
    }
}
