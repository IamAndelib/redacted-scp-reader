package app.redacted.reader.parser

import app.redacted.reader.model.PictureCredit
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import java.net.URLDecoder

private val Label = Regex("""(filenames?|authors?(?:\(s\))?|license|source(?: link)?|derivative of)\s*:?""", RegexOption.IGNORE_CASE)
private val LineEnds = setOf("br", "strong", "b")
private val Ending = Regex("""\.(?:jpe?g|png|gif|webp|svg|bmp)$""", RegexOption.IGNORE_CASE)
private val BetweenNames = Regex("[,;&]| and ")
private val LooksLikeFile = Regex("""\S+\.(?:jpe?g|png|gif|webp|svg|bmp)""", RegexOption.IGNORE_CASE)

/**
 * What the license box under an article says about its pictures. The box is written by hand, a label and a value per line:
 * a file name starts an entry, and what follows "Derivative Of" is about another picture.
 */
internal fun pictureCredits(page: Element): List<PictureCredit> {
    val found = mutableListOf<PictureCredit>()
    var current: PictureCredit? = null
    for (label in page.select(".licensebox strong, .licensebox b")) {
        val kind = Label.matchEntire(label.text().trim())?.groupValues?.get(1)?.lowercase() ?: continue
        val value = label.value()
        val text = value.joinToString("") { if (it is Element) it.text() else (it as? TextNode)?.text().orEmpty() }
            .trim().removePrefix(":").trim().ifEmpty { null }
        if (kind.startsWith("filename")) {
            current?.let(found::add)
            current = text?.let { PictureCredit(it) }
            continue
        }
        val entry = current ?: continue
        when {
            kind == "derivative of" -> {
                found += entry
                current = null
            }

            kind.startsWith("author") -> current = entry.copy(author = entry.author ?: text)

            kind == "license" -> current = entry.copy(license = entry.license ?: text)

            else -> current = entry.copy(sourceUrl = entry.sourceUrl ?: value.firstNotNullOfOrNull(::address))
        }
    }
    current?.let(found::add)
    return found.flatMap { credit -> fileNames(credit.fileName).map { credit.copy(fileName = it) } }
}

/** One entry can name several pictures. A comma inside a name separates nothing. */
private fun fileNames(text: String): List<String> =
    text.split(BetweenNames).map { it.trim() }.takeIf { names -> names.all(Ending::containsMatchIn) } ?: listOf(text)

/** Everything between a label and the end of its line. */
private fun Element.value(): List<Node> = buildList {
    var node: Node? = nextSibling()
    while (node != null && (node as? Element)?.normalName() !in LineEnds) {
        add(node)
        node = node.nextSibling()
    }
}

private fun address(node: Node): String? =
    (node as? Element)?.selectFirst("a[href]")?.attr("href")?.takeIf { it.startsWith("http://") || it.startsWith("https://") }

/**
 * Finds the credit of a picture by its address. People write the name a little differently in the box: without its ending,
 * with spaces for underscores. Nothing looser than that, because a wrong credit is worse than none.
 */
internal class PictureIndex(credits: List<PictureCredit>) {
    private val byName = credits.associateBy { it.fileName.simple() }
    private val byStem = credits.associateBy { it.fileName.simple().stem() }

    fun find(src: String): PictureCredit? = fileName(src).let { byName[it] ?: byStem[it.stem()] }

    fun description(alt: String, src: String): String? =
        alt.trim().takeUnless { it.isEmpty() || LooksLikeFile.matches(it) || it.simple() == fileName(src) }

    /** Sizes that the wiki made itself are named after the picture's folder. */
    private fun fileName(src: String): String {
        val parts = src.substringBefore('?').substringBefore('#').split('/')
        return (if ("local--resized-images" in parts) parts.getOrNull(parts.size - 2).orEmpty() else parts.last()).simple()
    }

    private fun String.simple(): String {
        val readable = try {
            URLDecoder.decode(replace("+", "%2B"), "UTF-8")
        } catch (_: IllegalArgumentException) {
            this
        }
        return readable.lowercase().filterNot { it.category == CharCategory.FORMAT }.replace('_', ' ').trim().removePrefix("file:")
    }

    private fun String.stem() = replace(Ending, "")
}
