package app.redacted.reader.parser

import app.redacted.reader.model.Article
import app.redacted.reader.model.ArticleFlag
import app.redacted.reader.model.Block
import app.redacted.reader.model.minutes
import app.redacted.reader.model.wordsBefore
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * The pages that are hardest to show, saved as `$CORPUS/hard/<slug>.html`, their later parts as `<slug>@<part>.html` and
 * what their frames hold in `$CORPUS/hard/frames/`, by the last piece of the frame's address. Each has to come whole, or
 * say what is missing. Skipped without them, see [CorpusTest].
 */
class HardPagesTest {
    @Test
    fun `a hard page is shown whole or says what is missing`() {
        val folder = System.getenv("CORPUS")?.let { File(it, "hard") }
        val pages = folder?.listFiles { f -> f.extension == "html" && '@' !in f.name }.orEmpty().sorted()
        assumeTrue("CORPUS has no hard pages", pages.isNotEmpty())
        val wrong = pages.flatMap { page -> check(folder!!, page.nameWithoutExtension, page.readText()).map { "${page.nameWithoutExtension}: $it" } }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    private fun check(folder: File, slug: String, first: String): List<String> {
        val saved = SavedFile(folder, slug)
        val source = saved.whole(first)
        val file = PartedFile.start(source, slug) ?: return listOf("isn't a page of the wiki")
        generateSequence { file.next?.let(saved::part) }.all(file::add)
        val article = file.article()
        report(article, file.next, saved.awaited)
        val neighbours = listOfNotNull(article.previous?.name, article.next?.name)
        // What a part says that the first one said already is in the file once.
        val lost = lostBesideNeighbours(source, article.blocks, neighbours, article.title, stylesOf(readHtml(source)))
        return listOfNotNull(
            "loses ${lost.size} words, such as ${lost.take(8)}".takeIf { lost.isNotEmpty() },
            "has nothing to show".takeIf { article.blocks.isEmpty() },
            "is missing a part and doesn't say so".takeIf { file.next != null && ArticleFlag.PARTIAL !in article.flags },
        )
    }

    /** What the page became, to read through. */
    private fun report(article: Article, next: Int?, awaited: Set<String>) {
        val every = article.blocks.everyBlock()
        val kinds = every.groupingBy { it::class.simpleName.orEmpty() }.eachCount().toSortedMap()
        val size = "${wordsBefore(article.blocks).last()} words, ${minutes(article.blocks)} min"
        println("HARD ${article.slug} | ${article.title} | ${article.flags} ${article.contentWarnings} | $size | $kinds")
        next?.let { println("  NEXT ${article.slug} $it") }
        awaited.forEach { println("  FRAME $it") }
        every.filterIsInstance<Block.Unsupported>().forEach { println("  WITHHELD ${it.html.replace(Regex("\\s+"), " ").take(260)}") }
    }

    /** The parts of the file [slug] in [folder], each with what its frames hold; a frame that isn't there is [awaited]. */
    private class SavedFile(private val folder: File, private val slug: String) {
        val awaited = mutableSetOf<String>()

        fun part(number: Int): String? = File(folder, "$slug@$number.html").takeIf { it.isFile }?.readText()?.let(::whole)

        fun whole(html: String): String {
            val held = ownFrames(html).associateWith { File(folder, "frames/${it.substringAfterLast('/')}.html") }
            awaited += held.filterValues { !it.isFile }.keys
            return withFound(html, held.filterValues { it.isFile }.mapValues { foundIn(it.value.readText()) })
        }
    }
}
