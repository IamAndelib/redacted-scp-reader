package app.redacted.reader.parser

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.stream.Collectors

/** Naming the author is a condition of using a page, so a page that names nobody must be in the app's own list. */
class AuthorsTest {
    /** Skipped without the real pages, see [CorpusTest]. The pages that name nobody are written to `build/unnamed.txt`. */
    @Test
    fun `every real page has an author`() {
        val files = System.getenv("CORPUS")?.let { File(it, "all").walk().filter { f -> f.name.startsWith("content_") }.toList() }
        assumeTrue("CORPUS is not set", !files.isNullOrEmpty())
        // One file at a time: they are large. Its pages side by side.
        val unnamed = files!!.flatMap { file ->
            Json.parseToJsonElement(file.readText()).jsonObject.entries.toList().parallelStream().filter { (_, page) ->
                val html = page.jsonObject.getValue("raw_content").jsonPrimitive.content
                WikiPage().credits(readHtml(html).body()).isEmpty()
            }.map { (slug, page) -> (page.jsonObject["link"]?.jsonPrimitive?.content ?: slug).lowercase() }
                .collect(Collectors.toList())
        }.distinct().sorted()
        File("build/unnamed.txt").writeText(unnamed.joinToString("\n", postfix = "\n"))
        println("${unnamed.size} pages name nobody")
        val listed = File("../data/src/main/resources/archive/authors.tsv")
            .takeIf { it.isFile }?.readLines().orEmpty().map { it.substringBefore('\t') }.toSet()
        assertEquals("pages without an author", emptyList<String>(), (unnamed - listed - FORGOTTEN).take(10))
    }

    private companion object {
        /** Made by accounts that are gone: the wiki itself doesn't say who wrote them. */
        val FORGOTTEN = setOf("scarlet-fever", "scp-3690", "scp-7614")
    }
}
