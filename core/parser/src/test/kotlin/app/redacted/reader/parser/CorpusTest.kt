package app.redacted.reader.parser

import app.redacted.reader.model.outline
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        val allLosses = mutableListOf<String>()
        files!!.sorted().forEach { file ->
            val pages = Json.parseToJsonElement(file.readText()).jsonObject
            val losses = mutableListOf<String>()
            var whole = 0
            var deepest = 0
            var outlined = 0
            var pictures = 0
            var credited = 0
            pages.forEach { (slug, page) ->
                val html = page.jsonObject.getValue("raw_content").jsonPrimitive.content
                val content = readHtml(html).body()
                val blocks = WikidotParser(pictureCredits(content)).parse(content)
                if (outline(blocks).size >= 2) outlined++
                blocks.pictures().forEach {
                    pictures++
                    if (it.credit?.license != null) credited++
                }
                if (blocks.none { it.hasUnsupported() }) whole++
                deepest = maxOf(deepest, blocks.depth())
                val lost = lostWords(html, blocks)
                if (lost.isNotEmpty()) losses += "$slug: ${lost.size} lost, such as ${lost.take(6)}"
            }
            println("${file.name}: ${pages.size} pages, $whole fully converted, ${losses.size} lose words, $deepest parts inside each other at most")
            allLosses += losses
            val enough = ENOUGH.getValue(file.name)
            println("  $outlined with two or more sections, $credited of $pictures pictures with a license")
            assertTrue("${file.name}: sections in $outlined", outlined >= enough.first)
            assertTrue("${file.name}: licenses of $credited", credited >= enough.second)
        }
        assertEquals(allLosses.take(30).joinToString("\n"), 0, allLosses.size)
    }

    private companion object {
        /**
         * How many pages have sections and how many pictures a license. In the newer series both will rise to about 475 and
         * 415 once the parts are converted that still aren't.
         */
        val ENOUGH = mapOf("content_series-1.json" to (980 to 360), "content_series-7.0.json" to (432 to 330))
    }
}
