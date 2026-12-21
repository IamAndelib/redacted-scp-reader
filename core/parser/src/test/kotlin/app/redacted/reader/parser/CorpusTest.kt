package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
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
 * environment variable CORPUS to a folder with `content_*.json` files from scp-data.tedivm.com to run it, in the folder
 * itself or in subfolders named after the kind of page (`items`, `tales`, `goi`). A file found twice is read once.
 */
class CorpusTest {
    @Test
    fun `no word of a real page gets lost`() {
        val root = System.getenv("CORPUS")?.let(::File)
        val files = root?.walk()?.filter { it.isFile && it.name.startsWith("content_") && it.name.endsWith(".json") }
            ?.groupBy { it.name }?.values?.map { copies -> copies.maxBy { it.path.length } }.orEmpty()
        assumeTrue("CORPUS is not set", files.isNotEmpty())
        val allLosses = mutableListOf<String>()
        val wholeByKind = mutableMapOf<String, Int>()
        files.sortedBy { it.path }.forEach { file ->
            val kind = file.parentFile.name.takeIf { it in WHOLE_KINDS } ?: "items"
            val pages = Json.parseToJsonElement(file.readText()).jsonObject
            val losses = mutableListOf<String>()
            var whole = 0
            var deepest = 0
            var outlined = 0
            var pictures = 0
            var credited = 0
            var bars = 0
            var barsRead = 0
            val kinds = mutableMapOf<String, Int>()
            val alone = mutableMapOf<String, Int>()
            val held = mutableListOf<Set<String>>()
            var logs = 0
            var logPages = 0
            var hidden = 0
            var hiddenPages = 0
            var leading = 0
            pages.forEach { (slug, page) ->
                val html = page.jsonObject.getValue("raw_content").jsonPrimitive.content
                val content = readHtml(html).body()
                val title = page.jsonObject["title"]?.jsonPrimitive?.content.orEmpty().removeSuffix(" - SCP Foundation").ifEmpty { slug }
                val led = neighbours(WikidotParser(pictureCredits(content)).parse(content), title)
                val blocks = led.blocks
                // The names of the files before and after are shown on their cards, and the page's own name in the bar.
                val named = listOfNotNull(led.previous?.name, led.next?.name).takeIf { it.isNotEmpty() }?.let { names ->
                    leading++
                    if (leading <= 3) println("  leads on: $slug: ${led.previous?.name} | ${led.next?.name}")
                    Block.Paragraph(listOf(Span.Text((names + title).joinToString(" "))))
                }
                val bar: org.jsoup.nodes.Element? = content.selectFirst(".anom-bar-container")
                if (bar != null) {
                    bars++
                    if (classBar(bar) != null) barsRead++
                }
                if (outline(blocks).size >= 2) outlined++
                blocks.pictures().forEach {
                    pictures++
                    if (it.credit?.license != null) credited++
                }
                if (blocks.none { it.hasUnsupported() }) whole++
                val found = blocks.flatMap { it.unsupportedKinds() }.toSet()
                found.forEach { kinds.merge(it, 1, Int::plus) }
                found.singleOrNull()?.let { alone.merge(it, 1, Int::plus) }
                if (found.isNotEmpty()) held += found
                deepest = maxOf(deepest, blocks.depth())
                val logged = blocks.everyBlock().count { it is Block.Log }
                logs += logged
                if (logged > 0) logPages++
                hiddenWords(html).takeIf { it > 0 }?.let {
                    hidden += it
                    hiddenPages++
                }
                // The line may write the page's own name in other capitals than its title.
                val titleWords = if (named != null) title.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).toSet() else emptySet()
                val lost = lostWords(html, blocks + listOfNotNull(named)).filterNot { it.lowercase() in titleWords }
                if (lost.isNotEmpty()) losses += "$slug: ${lost.size} lost, such as ${lost.take(6)}"
                // The word check leaves out what the app draws with its own labels; each of those must have its block.
                val drawn = readableBars(content)
                // A bar inside a part that isn't converted yet is behind "open the original", not lost.
                val shown = blocks.everyBlock().sumOf { block ->
                    when (block) {
                        is Block.ClassBar -> 1
                        is Block.Unsupported -> readableBars(readHtml(block.html).body())
                        else -> 0
                    }
                }
                if (drawn != shown) losses += "$slug: $drawn class bars on the page, $shown shown"
            }
            println(
                "${file.name}: ${pages.size} pages, $whole fully converted, ${losses.size} lose words, $deepest parts inside each other at most",
            )
            allLosses += losses
            wholeByKind.merge(kind, whole, Int::plus)
            println("  $logs logs found, in $logPages pages; $leading pages lead to the file before or after")
            println("  $hidden words hidden on the wiki left out, in $hiddenPages pages")
            println(
                "  $outlined with two or more sections, $credited of $pictures pictures with a license, $barsRead of $bars class bars read",
            )
            println("  Not converted yet, pages with it (and pages held back by it alone):")
            kinds.entries.sortedByDescending { it.value }.take(25).forEach { (kind, n) -> println("    $n (${alone[kind] ?: 0}) $kind") }
            // Which kind to do next, so the most pages become whole.
            val done = mutableSetOf<String>()
            val steps = mutableListOf<String>()
            while (steps.size < 15) {
                val next = kinds.keys.filter { it !in done }.maxByOrNull { k -> held.count { (it - done - k).isEmpty() } } ?: break
                done += next
                steps += "$next → ${whole + held.count { (it - done).isEmpty() }}"
            }
            println("  In that order, whole pages: ${steps.joinToString(", ")}")
            ENOUGH[file.name]?.let { enough ->
                assertTrue("${file.name}: sections in $outlined", outlined >= enough.first)
                assertTrue("${file.name}: licenses of $credited", credited >= enough.second)
            }
            WHOLE[file.name]?.let { assertTrue("${file.name}: only $whole pages whole, were $it", whole >= it) }
        }
        println("Whole pages by kind: $wholeByKind")
        // With the whole dump present, every kind of page holds its floor.
        if (wholeByKind.keys.containsAll(WHOLE_KINDS.keys)) {
            WHOLE_KINDS.forEach { (kind, floor) ->
                assertTrue(
                    "$kind: only ${wholeByKind[kind]} pages whole, were $floor",
                    wholeByKind.getValue(kind) >= floor,
                )
            }
        }
        assertEquals(allLosses.take(30).joinToString("\n"), 0, allLosses.size)
    }

    private companion object {
        /**
         * How many pages have sections and how many pictures a license. In the newer series both will rise to about 475 and
         * 415 once the parts are converted that still aren't.
         */
        val ENOUGH = mapOf("content_series-1.json" to (980 to 360), "content_series-7.0.json" to (432 to 330))

        /** Pages converted whole today: a change may add to these, never take away. */
        val WHOLE = mapOf("content_series-1.json" to 937, "content_series-7.0.json" to 338)

        /** The same for each kind of page in the whole dump (SCP items, tales, Group of Interest formats). */
        val WHOLE_KINDS = mapOf("items" to 7584, "tales" to 5115, "goi" to 357)
    }
}
