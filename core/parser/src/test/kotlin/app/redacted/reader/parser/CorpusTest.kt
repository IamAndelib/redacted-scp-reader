package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.plainText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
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
            pages.forEach { (slug, page) ->
                val html = page.jsonObject.getValue("raw_content").jsonPrimitive.content
                val blocks = parser.parse(html)
                if (blocks.none { it.hasUnsupported() }) whole++
                val before = Jsoup.parse(html).apply {
                    select(LEFT_OUT).remove()
                    removeRepeatedCloseLinks()
                }.text()
                val lost = before.words().toMutableList().apply { blocks.flatMap { it.text().words() }.forEach(::remove) }
                if (lost.isNotEmpty()) losses += "$slug: ${lost.size} lost, such as ${lost.take(6)}"
            }
            println("${file.name}: ${pages.size} pages, $whole fully converted, ${losses.size} lose words")
            allLosses += losses
        }
        assertEquals(allLosses.take(30).joinToString("\n"), 0, allLosses.size)
    }

    /** Some folded sections have the same "close" link above and below the text. The app keeps one. */
    private fun Document.removeRepeatedCloseLinks() = select(".collapsible-block-unfolded").forEach { section ->
        val links = section.children().filter { it.hasClass("collapsible-block-unfolded-link") }
        links.drop(1).filter { it.text() == links.first().text() }.forEach { it.remove() }
    }

    private fun String.words() = split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

    private fun Block.children(): List<Block> = when (this) {
        is Block.Quote -> blocks
        is Block.ListBlock -> items.flatten()
        is Block.Collapsible -> blocks
        else -> emptyList()
    }

    private fun Block.hasUnsupported(): Boolean = this is Block.Unsupported || children().any { it.hasUnsupported() }

    private fun Block.text(): String = when (this) {
        is Block.Heading -> spans.plainText()
        is Block.Paragraph -> spans.plainText()
        is Block.Image -> caption.plainText()
        is Block.Unsupported -> Jsoup.parse(html).apply {
            select(LEFT_OUT).remove()
            removeRepeatedCloseLinks()
        }.text()
        is Block.Collapsible -> "$showLabel $hideLabel"
        else -> ""
    } + children().joinToString("") { " " + it.text() }

    private companion object {
        /** The license box and credit button are page information; footnote numbers are kept as numbers, not words. */
        const val LEFT_OUT = ".licensebox, .creditRate, sup.footnoteref"
    }
}
