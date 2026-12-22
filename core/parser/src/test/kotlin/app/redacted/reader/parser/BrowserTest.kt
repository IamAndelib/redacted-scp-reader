package app.redacted.reader.parser

import app.redacted.reader.parser.css.COUNTED
import app.redacted.reader.parser.css.GONE
import app.redacted.reader.parser.css.PLACED
import app.redacted.reader.parser.css.REVEALED
import org.jsoup.nodes.Comment
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.IdentityHashMap

/**
 * What the page's CSS hides, read by [stylesOf] and by a phone's browser, element by element. Each page in
 * `$CORPUS/browser/<folder>/<slug>.html` is one a browser has laid out (400 px wide, scripts off, nothing fetched, folds
 * and tabs open), with each element that holds words marked `data-browser` = shown, hidden, mixed or moving, and each
 * `::before` and `::after` that writes something marked `data-browser-before` / `-after` = "shown …" or "hidden …".
 * Skipped without them, see [CorpusTest].
 */
class BrowserTest {
    @Test
    fun `what the page hides, the reader hides, and nothing more`() {
        val pages = System.getenv("CORPUS")?.let { File(it, "browser").walk().filter { f -> f.extension == "html" }.toList() }
        assumeTrue("CORPUS has no pages laid out by a browser", !pages.isNullOrEmpty())
        val found = pages!!.sorted().flatMap { compare(it.nameWithoutExtension, it.readText()) }
        val counts = found.groupingBy { it.kind }.eachCount()
        println("Browser check: ${pages.size} pages, ${counts.toSortedMap()}")
        val wrong = found.filter { it.kind == SHOWN_HIDDEN || it.kind == HIDDEN_SHOWN }
        wrong.groupBy { it.page }.forEach { (page, list) -> println("  $page: ${list.joinToString("; ") { it.say() }}") }
        assertEquals("words a browser hides and the reader shows", 0, wrong.filter { it.kind == HIDDEN_SHOWN }.sumOf { it.words })
        assertEquals("words a browser shows and the reader hides", 0, wrong.filter { it.kind == SHOWN_HIDDEN }.sumOf { it.words })
    }

    private class Found(val page: String, val kind: String, val element: Element, val words: Int, val why: String) {
        fun say() = "${element.normalName()}${element.className().takeIf { it.isNotBlank() }?.let { ".$it" }.orEmpty()} " +
            "($words words$why)"
    }

    private fun compare(page: String, html: String): List<Found> {
        val document = readHtml(html)
        val content = document.selectFirst("#page-content") ?: return emptyList()
        val browser = IdentityHashMap<Element, Map<String, String>>()
        for (element in document.select("*")) {
            val marks = MARKS.associateWith(element::attr).filterValues { it.isNotEmpty() }
            if (marks.isNotEmpty()) browser[element] = marks
            MARKS.forEach(element::removeAttr)
        }
        val own = IdentityHashMap<Element, List<TextNode>>()
        content.select("*").forEach { own[it] = it.textNodes().filter { node -> !node.isBlank } }
        val before = IdentityHashMap<TextNode, Unit>().apply { document.select("*").flatMap { it.textNodes() }.forEach { put(it, Unit) } }
        // What ::after writes comes after this, what ::before writes first, even where the element's own words go.
        content.select("*").forEach { it.appendChild(Comment("")) }
        stylesOf(document).apply(content)
        return content.select("*").flatMap { element ->
            val marks = browser[element].orEmpty()
            listOfNotNull(words(page, element, marks, own[element].orEmpty(), content)) +
                PSEUDO.mapNotNull { (mark, end) -> written(page, element, marks[mark], end(element)?.takeUnless(before::containsKey), content) }
        }
    }

    /** The element's own words: shown, or not, by each. */
    private fun words(page: String, element: Element, marks: Map<String, String>, text: List<TextNode>, content: Element): Found? {
        val browser = marks["data-browser"]
        if (browser == null || text.isEmpty()) return null
        val count = text.sumOf { it.text().split(Regex("\\s+")).count { word -> word.any(Char::isLetterOrDigit) } }
        val left = text.count { it.parent() != null }
        val box = box(element, content)
        val reader = when {
            box != null -> box
            left == 0 -> "hidden"
            left < text.size -> "mixed"
            else -> "shown"
        }
        val why = gone(element, content)?.let { ", by $it" } ?: if (left == 0) ", taken out" else ""
        return Found(page, kindOf(browser, reader), element, count, why + (marks[WHY]?.let { "; browser: $it" } ?: ""))
    }

    /** What the reader does with the element and all inside it: offers it as the original, hides it, or neither (null). */
    private fun box(element: Element, content: Element): String? = when {
        around(element, content).any { it.hasAttr(PLACED) || it.hasAttr(COUNTED) || it.hasAttr(REVEALED) } -> OFFERED
        gone(element, content) != null -> "hidden"
        else -> null
    }

    private fun gone(element: Element, content: Element) = around(element, content).firstNotNullOfOrNull { it.attr(GONE).takeIf(String::isNotEmpty) }

    private fun around(element: Element, content: Element) = generateSequence(element) { it.parent() }.takeWhile { it !== content.parent() }

    /** What a `::before` or `::after` writes: the browser's computed content, and the words the reader put there. */
    private fun written(page: String, element: Element, browser: String?, reader: TextNode?, content: Element): Found? {
        if (browser == null && reader == null) return null
        if (browser != null && "counter" in browser) return Found(page, COUNTER, element, 0, "")
        val strings = browser?.let { Regex("\"((?:[^\"\\\\]++|\\\\.)*+)\"").findAll(it).joinToString("") { m -> m.groupValues[1] } }.orEmpty()
        val shows = browser?.startsWith("shown") == true && (strings.any(Char::isLetterOrDigit) || "attr(" in browser)
        val count = (reader?.text() ?: strings).split(Regex("\\s+")).count { it.any(Char::isLetterOrDigit) }
        val shown = if (reader == null) "hidden" else box(element, content) ?: "shown"
        return Found(page, kindOf(if (shows) "shown" else "hidden", shown), element, count, ", written")
    }

    private fun kindOf(browser: String, reader: String) = when {
        browser == "moving" || browser == "mixed" || reader == "mixed" -> UNSURE
        reader == OFFERED -> OFFERED
        browser == reader -> "same"
        browser == "shown" -> SHOWN_HIDDEN
        else -> HIDDEN_SHOWN
    }

    private companion object {
        val MARKS = listOf("data-browser", "data-browser-before", "data-browser-after", WHY)
        val PSEUDO = listOf<Pair<String, (Element) -> TextNode?>>(
            "data-browser-before" to { it.childNodes().firstOrNull() as? TextNode },
            "data-browser-after" to { it.childNodes().lastOrNull() as? TextNode },
        )
        const val SHOWN_HIDDEN = "browser shows, reader hides"
        const val HIDDEN_SHOWN = "browser hides, reader shows"
        const val OFFERED = "offered as the original"
        const val UNSURE = "partly, or moving"
        const val COUNTER = "counter"
        const val WHY = "data-browser-why"
    }
}
