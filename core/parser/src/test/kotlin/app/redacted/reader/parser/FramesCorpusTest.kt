package app.redacted.reader.parser

import app.redacted.reader.model.Block
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * The small pages that real authors set in frames, one `["slug", "html"]` a line in `$CORPUS/frames.jsonl`. Skipped without
 * it, see [CorpusTest].
 */
class FramesCorpusTest {
    @Test
    fun `no word of a real frame gets lost`() {
        val file = System.getenv("CORPUS")?.let { File(it, "frames.jsonl") }
        assumeTrue("CORPUS has no frames", file?.isFile == true)
        val kinds = sortedMapOf<String, Int>()
        val losses = mutableListOf<String>()
        file!!.forEachLine { line ->
            val (slug, html) = Json.parseToJsonElement(line).jsonArray.map { it.jsonPrimitive.content }
            val page = withFound("""<div id="page-content"><iframe src="$FRAME"></iframe></div>""", mapOf(FRAME to foundIn(html)))
            val shown = WikidotParser().parse(page).single()
            val held = (listOf(shown) + listOf(shown).everyBlock()).any { it is Block.Unsupported }
            kinds.merge(shown::class.simpleName + if (held) " withheld" else "", 1, Int::plus)
            if (shown is Block.Unsupported || shown is Block.Live) return@forEachLine
            val lost = lostWords("""<div id="page-content">${readHtml(html).body().html()}</div>""", listOf(shown), stylesOf(readHtml(html)))
            if (lost.isNotEmpty()) losses += "$slug: ${lost.size} lost, such as ${lost.take(6)}"
        }
        println("frames: $kinds")
        assertEquals(losses.joinToString("\n"), 0, losses.size)
    }

    private companion object {
        const val FRAME = "/scp-0000/html/63d4a27-42509"
    }
}
