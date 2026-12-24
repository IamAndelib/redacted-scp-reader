package app.redacted.reader.parser

import app.redacted.reader.model.ArticleFlag
import app.redacted.reader.model.Block
import app.redacted.reader.model.marks
import app.redacted.reader.model.outline
import app.redacted.reader.parser.css.COMPONENTS
import app.redacted.reader.parser.css.COUNTED
import app.redacted.reader.parser.css.GONE
import app.redacted.reader.parser.css.PLACED
import app.redacted.reader.parser.css.REVEALED
import app.redacted.reader.parser.css.Styles
import app.redacted.reader.parser.css.readStyles
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jsoup.nodes.Element
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/** A link to words on its own page, as a block's text for programmers has it. */
private val InPage = Regex("""Link\(href=#([^,]+), """)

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
        val layersByKind = mutableMapOf<String, MutableMap<String, Int>>()
        files.sortedBy { it.path }.sideBySide { file, report ->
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
            var links = 0
            var leadThere = 0
            var bare = 0
            var styled = 0
            var importing = 0
            val warnings = mutableListOf<ContentWarnings>()
            val layers = sortedMapOf<String, Int>()
            pages.forEach { (slug, page) ->
                val html = framed(page.jsonObject.getValue("raw_content").jsonPrimitive.content)
                val css = moduleCss(page.jsonObject["raw_source"]?.jsonPrimitive?.content.orEmpty())
                val styles = Styles(listOf(readStyles(css)))
                if (css.isNotBlank()) styled++
                if (css.contains("@import", ignoreCase = true)) importing++
                val content = readHtml(html).getElementById("page-content")!!
                // What leaves the text with the box must be the box alone.
                val boxed = content.select(ADULT_BOX).text().length
                assertTrue("$slug: $boxed characters in its box for adults", boxed < 3_000)
                warnings += contentWarnings(content)
                val title = page.jsonObject["title"]?.jsonPrimitive?.content.orEmpty().removeSuffix(" - SCP Foundation").ifEmpty { slug }
                val led = neighbours(WikidotParser(pictureCredits(content), styles).parse(content), title)
                layers(content).forEach { (layer, n) -> layers.merge(layer, n, Int::plus) }
                val blocks = led.blocks
                val neighbours = listOfNotNull(led.previous?.name, led.next?.name)
                if (neighbours.isNotEmpty()) {
                    leading++
                    if (leading <= 3) report.appendLine("  leads on: $slug: ${led.previous?.name} | ${led.next?.name}")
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
                val leading = blocks.marks()
                InPage.findAll(blocks.toString()).forEach { link ->
                    links++
                    if (link.groupValues[1] in leading) leadThere++
                }
                bare += blocks.everyBlock().count { it is Block.ListBlock && !it.marked }
                val logged = blocks.everyBlock().count { it is Block.Log }
                logs += logged
                if (logged > 0) logPages++
                hiddenWords(html, styles).takeIf { it > 0 }?.let {
                    hidden += it
                    hiddenPages++
                }
                val lost = lostBesideNeighbours(html, blocks, neighbours, title, styles)
                if (lost.isNotEmpty()) losses += "$slug: ${lost.size} lost, such as ${lost.take(6)}"
                val marks = lostMarks(content, blocks)
                if (marks.isNotEmpty()) losses += "$slug: footnote numbers $marks lost"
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
            report.appendLine(
                "${file.name}: ${pages.size} pages, $whole fully converted, ${losses.size} lose words, $deepest parts inside each other at most",
            )
            synchronized(allLosses) {
                allLosses += losses
                wholeByKind.merge(kind, whole, Int::plus)
                layers.forEach { (layer, n) -> layersByKind.getOrPut(kind, ::sortedMapOf).merge(layer, n, Int::plus) }
            }
            report.appendLine("  $logs logs found, in $logPages pages; $leading pages lead to the file before or after")
            report.appendLine("  $hidden words hidden on the wiki left out, in $hiddenPages pages; $styled pages with CSS of their own, $importing import more")
            report.appendLine(
                "  ${warnings.count { it.kinds.isNotEmpty() }} pages say what they warn about, " +
                    "${warnings.count { ArticleFlag.WARNED in it.flags }} only that they do, ${warnings.count { ArticleFlag.ADULT in it.flags }} for adults",
            )
            report.appendLine("  Parts by layer: $layers")
            report.appendLine("  $leadThere of $links links to words on their page lead there; $bare lists without dots")
            report.appendLine(
                "  $outlined with two or more sections, $credited of $pictures pictures with a license, $barsRead of $bars class bars read",
            )
            report.appendLine("  Not converted yet, pages with it (and pages held back by it alone):")
            kinds.entries.sortedByDescending { it.value }.take(25).forEach { (kind, n) -> report.appendLine("    $n (${alone[kind] ?: 0}) $kind") }
            // Which kind to do next, so the most pages become whole.
            val done = mutableSetOf<String>()
            val steps = mutableListOf<String>()
            while (steps.size < 15) {
                val next = kinds.keys.filter { it !in done }.maxByOrNull { k -> held.count { (it - done - k).isEmpty() } } ?: break
                done += next
                steps += "$next → ${whole + held.count { (it - done).isEmpty() }}"
            }
            report.appendLine("  In that order, whole pages: ${steps.joinToString(", ")}")
            ENOUGH[file.name]?.let { enough ->
                assertTrue("${file.name}: sections in $outlined", outlined >= enough.first)
                assertTrue("${file.name}: licenses of $credited", credited >= enough.second)
            }
            WHOLE[file.name]?.let { assertTrue("${file.name}: only $whole pages whole, were $it", whole >= it) }
        }
        println("Whole pages by kind: $wholeByKind")
        layersByKind.forEach { (kind, layers) -> println("Parts by layer, $kind: $layers") }
        // Lost words first: they matter more than how many pages convert whole.
        assertEquals(allLosses.take(30).joinToString("\n"), 0, allLosses.size)
        // With the whole dump present, every kind of page holds its floor.
        if (wholeByKind.keys.containsAll(WHOLE_KINDS.keys)) {
            assertTrue("only ${wholeByKind.values.sum()} pages whole", wholeByKind.values.sum() >= ENOUGH_WHOLE)
            WHOLE_KINDS.forEach { (kind, floor) ->
                assertTrue(
                    "$kind: only ${wholeByKind[kind]} pages whole, were $floor",
                    wholeByKind.getValue(kind) >= floor,
                )
            }
        }
    }

    /** Reads some files at a time: one after another they take minutes. Each one's report is printed whole, in the order of the files. */
    private fun List<File>.sideBySide(read: (File, StringBuilder) -> Unit) {
        val threads = Executors.newFixedThreadPool(READERS)
        try {
            map { file -> threads.submit(Callable { StringBuilder().also { read(file, it) } }) }.forEach { print(it.get()) }
        } finally {
            threads.shutdownNow()
        }
    }

    private companion object {
        const val READERS = 4

        /**
         * How many pages have sections and how many pictures a license. In the newer series both will rise to about 475 and
         * 415 once the parts are converted that still aren't.
         */
        val ENOUGH = mapOf("content_series-1.json" to (980 to 360), "content_series-7.0.json" to (432 to 330))

        /** Pages converted whole today: a change may add to these, never take away. */
        val WHOLE = mapOf("content_series-1.json" to 969, "content_series-7.0.json" to 450)

        /** The same for each kind of page in the whole dump (SCP items, tales, Group of Interest formats). */
        val WHOLE_KINDS = mapOf("items" to 9373, "tales" to 6621, "goi" to 788)

        /** Milestone 1.3d is done when this many of the dump's 17,693 pages convert whole. */
        const val ENOUGH_WHOLE = 16_000
    }
}

/**
 * The CSS of a page's `[[module CSS]]` blocks, from its source in the dump: the live page carries the same text in its
 * style blocks. Blocks in comments (`[!-- --]`) or shown as code (`[[code]]`) don't style the page.
 */
internal fun moduleCss(source: String): String {
    val live = source.replace(Regex("""\[!--.*?--]""", RegexOption.DOT_MATCHES_ALL), "")
        .replace(Regex("""\[\[code[^\]]*]].*?\[\[/code]]""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)), "")
    return Regex("""\[\[module\s+css[^\]]*]](.*?)\[\[/module]]""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        .findAll(live).joinToString("\n") { it.groupValues[1] }
}

/**
 * The dump's content in the live page's frame, so that selectors written for the live page match. The frame is put
 * around the parsed content: some pages close more boxes than they open, which would end a frame written as text early.
 */
internal fun framed(content: String): String {
    val body = readHtml(content).body()
    val page = Element("div").id("page-content").appendChildren(body.childNodes().toList())
    return body.appendChild(Element("div").id("main-content").appendChild(page)).outerHtml()
}

/** The parts of the page each layer of its CSS took: hidden by each way, shared components' narrow copies, and parts a
 * touch shows, placed out of reading order or numbered by a counter (these are offered from the original). */
private fun layers(content: Element): Map<String, Int> = buildMap {
    content.select("[$GONE]").forEach { merge("hidden by ${it.attr(GONE)}", 1, Int::plus) }
    put("narrow copy kept", content.select(COMPONENT_PARTS).count { it.hasAttr(GONE) })
    put("shown on a touch", content.select("[$REVEALED]").size)
    put("placed", content.select("[$PLACED]").size)
    put("counted", content.select("[$COUNTED]").size)
}

private val COMPONENT_PARTS = COMPONENTS.rules.flatMap { rule -> rule.selectors.map { it.text } }.joinToString(", ")
