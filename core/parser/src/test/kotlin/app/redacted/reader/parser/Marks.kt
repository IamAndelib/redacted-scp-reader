package app.redacted.reader.parser

import app.redacted.reader.model.Block
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.jsoup.nodes.Element

private val Mark = Regex(""""type":"footnote","number":(\d+)""")

/**
 * The footnote numbers that [content], once it was read, shows more often than [blocks] have them, in the text or in a
 * part offered from the original. The word check can't see them, as it leaves numbers out.
 */
internal fun lostMarks(content: Element, blocks: List<Block>): Set<Int> {
    val read = Mark.findAll(Json.encodeToString(ListSerializer(Block.serializer()), blocks)).map { it.groupValues[1].toInt() }
    val offered = blocks.everyBlock().filterIsInstance<Block.Unsupported>().flatMap { readHtml(it.html).marks() }
    val kept = (read + offered).groupingBy { it }.eachCount()
    return content.marks().groupingBy { it }.eachCount().filter { (number, times) -> times > (kept[number] ?: 0) }.keys
}

private fun Element.marks(): List<Int> = select("sup.footnoteref")
    .filter { mark -> !mark.isHidden() && mark.parents().none { it.isHidden() } }
    .mapNotNull { it.text().trim().toIntOrNull() }
