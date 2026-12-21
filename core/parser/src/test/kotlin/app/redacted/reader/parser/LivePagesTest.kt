package app.redacted.reader.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Whole pages as the wiki sends them, saved as `$CORPUS/live/<slug>.html`. Skipped without them, see [CorpusTest]. */
class LivePagesTest {
    @Test
    fun `saved pages become articles without losing a word`() {
        val pages = System.getenv("CORPUS")?.let { File(it, "live").listFiles { f -> f.extension == "html" } }
        assumeTrue("CORPUS has no live pages", !pages.isNullOrEmpty())
        pages!!.sorted().forEach { page ->
            val slug = page.nameWithoutExtension
            val article = WikiPage().article(page.readText(), slug)
            assertNotNull(slug, article)
            val neighbours = listOfNotNull(article!!.previous?.name, article.next?.name)
            assertEquals(slug, emptyList<String>(), lostBesideNeighbours(page.readText(), article.blocks, neighbours, article.title))
            val open = article.blocks.count { it.hasUnsupported() }
            println("$slug: ${article.title}, by ${article.credits.map { it.name }}, $open parts not converted")
            CREDITS[slug]?.let { assertEquals(slug, it, article.credits.map { credit -> credit.name }) }
            NOT_CONVERTED[slug]?.let { assertEquals(slug, it, open) }
        }
    }

    private companion object {
        val CREDITS = mapOf("scp-173" to listOf("Moto42"), "scp-087" to listOf("Zaeyde"), "scp-364" to emptyList())

        /** One of the pictures in SCP-087 is a small web page of its own. */
        val NOT_CONVERTED = mapOf("scp-173" to 0, "scp-087" to 1, "scp-364" to 0)
    }
}
