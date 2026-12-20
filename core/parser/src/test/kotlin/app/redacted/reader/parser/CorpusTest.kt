package app.redacted.reader.parser

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Runs the parser on real pages and checks that no word gets lost. The pages aren't in the repository: set the
 * environment variable CORPUS to a folder with `content_*.json` files from scp-data.tedivm.com to run it.
 */
class CorpusTest {
    @Test
    fun `no word of a real page gets lost`() {
        val files = System.getenv("CORPUS")?.let { File(it).listFiles { f -> f.name.startsWith("content_") } }
        assumeTrue("CORPUS is not set", !files.isNullOrEmpty())
        val parser = WikidotParser()
        val allLosses = mutableListOf<String>()
        files!!.sorted().forEach { file ->
            val pages = Json.parseToJsonElement(file.readText()).jsonObject
            val losses = mutableListOf<String>()
            var whole = 0
            var deepest = 0
            pages.forEach { (slug, page) ->
                val html = page.jsonObject.getValue("raw_content").jsonPrimitive.content
                val blocks = parser.parse(html)
                if (blocks.none { it.hasUnsupported() }) whole++
                deepest = maxOf(deepest, blocks.depth())
                val lost = lostWords(html, blocks)
                if (lost.isNotEmpty()) losses += "$slug: ${lost.size} lost, such as ${lost.take(6)}"
            }
            println("${file.name}: ${pages.size} pages, $whole fully converted, ${losses.size} lose words, $deepest parts inside each other at most")
            allLosses += losses
        }
        assertEquals(allLosses.take(30).joinToString("\n"), 0, allLosses.size)
    }
}
