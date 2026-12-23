package app.redacted.reader.parser

import app.redacted.reader.model.ArticleFlag
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.select.NodeFilter
import org.jsoup.select.NodeFilter.FilterResult

/** What a page warns about: [kinds] in its own words, short enough for the summary, and whether it is for adults or only says "warning". */
internal data class ContentWarnings(val kinds: List<String> = emptyList(), val flags: Set<ArticleFlag> = emptySet())

/** The wiki's box that asks for the reader's age. Its words are the same on every page, but for the kinds switched on. */
internal const val ADULT_BOX = "#u-adult-warning"

/** The kinds the box knows. It explains them the same way everywhere, so their names say enough. */
private val KnownKinds = setOf(
    "Sexual References",
    "Sexually Explicit",
    "Sexual Assault",
    "Gore",
    "Child Abuse",
    "Self-Harm",
    "Suicide",
    "Torture",
)

/** Where a warning stands that isn't in the wiki's box: the credits window, the author's boxes, or the top of the text. */
private const val ABOUT_BOXES = "#u-credit-view, .authorbox, .info-container"
private const val TOP = 1_500

/** What the summary has room for. */
private const val LONGEST = 220
private const val MOST = 8

private val Label = Regex(
    """^[^\p{L}\p{N}]*(?:(?:content|trigger) (?:warning|advisory)s?|CW|TW)(?=[^\p{L}\p{N}]|$)(?:\s*[:;.\-–—]+)?[^\p{L}\p{N}]*""",
    RegexOption.IGNORE_CASE,
)
private val Opening = Regex("""^(?:this|the following) (?:article|file|page|story|tale|work|piece) contains """, RegexOption.IGNORE_CASE)
private val SaysWhatIsInIt = Regex(
    """^[^\p{L}\p{N}]*(?:(?:this|the following) [\p{L} ]{1,40} )?(?:contains?|features?|depicts?|mentions?|includes?|discusses) .*""",
    RegexOption.IGNORE_CASE,
)

internal fun contentWarnings(content: Element): ContentWarnings {
    val adult = content.selectFirst(ADULT_BOX)
    val flags = if (adult == null) emptySet() else setOf(ArticleFlag.ADULT)
    val kinds = adult?.let(::switchedOn).orEmpty()
    if (kinds.isNotEmpty()) return ContentWarnings(kinds, flags)

    val button = content.selectFirst("div.content-warning.creditRate") != null || content.select("p").any { it.pointsUp() }
    val boxes = content.select(ABOUT_BOXES).map(::lines)
    val labelled = (boxes + listOf(lines(content, TOP))).firstNotNullOfOrNull(::labelled)
    val words = labelled?.takeIf { it.isNotEmpty() }
        ?: boxes.takeIf { button }?.flatten()?.firstOrNull { SaysWhatIsInIt.matches(it.text) }?.let { listOf(it.text) }
    val short = words.orEmpty().map(::brief).filter { it.isNotEmpty() }
        .takeIf { it.size <= MOST && it.sumOf(String::length) <= LONGEST }.orEmpty()
    val unsaid = short.isEmpty() && (button || labelled != null)
    return ContentWarnings(short, if (unsaid) flags + ArticleFlag.WARNED else flags)
}

/** Without what every such line starts with: under "content warning", "This article contains" says nothing. */
private fun brief(line: String): String =
    line.replaceFirst(Opening, "").trimStart('-', '–', '—', '•', '*', ' ').replaceFirstChar(Char::uppercase)

/** A kind that is off has `none` in its style, or what is left of the wiki's template: no browser shows either. */
private fun switchedOn(box: Element): List<String> = box.select(".content-descriptor span")
    .filter { it.style("display") in setOf("block", "inline-block") }
    .map { it.text().trim() }.filter { it.isNotEmpty() }
    .map { kind -> kind.substringBefore(':').takeIf { it in KnownKinds } ?: kind }

/** The words after a label such as "Content warning:", or the line or list under it. Null without a label. */
private fun labelled(lines: List<Line>): List<String>? {
    val at = lines.indexOfFirst { Label.containsMatchIn(it.text) }.takeIf { it >= 0 } ?: return null
    val line = lines[at]
    val beside = line.text.replaceFirst(Label, "")
    if (beside.isNotEmpty() && !line.closed) return listOf(beside)
    val under = lines.drop(at + 1)
    return under.takeWhile { it.item }.ifEmpty { under.take(1) }.map { it.text }
}

/** One line as the page shows it: an [item] of a list, or the label of a fold that is [closed]. */
private data class Line(val text: String, val item: Boolean, val closed: Boolean)

/** The lines of [box], as far as [enough] characters. Without the wiki's own boxes and buttons. */
private fun lines(box: Element, enough: Int = Int.MAX_VALUE): List<Line> {
    val lines = mutableListOf<Line>()
    val text = StringBuilder()
    var read = 0
    fun end(of: Node) {
        val line = text.toString().replace(Regex("\\s+"), " ").trim()
        text.clear()
        if (line.none(Char::isLetterOrDigit)) return
        val around = generateSequence(of.parent() as? Element) { it.parent() }.takeWhile { it != box }.toList()
        lines += Line(line, around.any { it.normalName() == "li" }, around.any { it.hasClass("collapsible-block-folded") })
        read += line.length
    }
    var last: Node = box
    box.filter(object : NodeFilter {
        override fun head(node: Node, depth: Int): FilterResult {
            if (read >= enough) return FilterResult.STOP
            if (node is Element && node != box) {
                if (node.isNoWarning()) return FilterResult.SKIP_ENTIRELY
                if (node.breaksLine()) end(last)
            }
            if (node is TextNode) {
                text.append(node.wholeText)
                last = node
            }
            return FilterResult.CONTINUE
        }

        override fun tail(node: Node, depth: Int): FilterResult {
            if (node is Element && node.breaksLine()) end(last)
            return FilterResult.CONTINUE
        }
    })
    end(last)
    return lines
}

private fun Element.breaksLine() = normalName() == "br" || normalName() !in INLINE

private fun Element.isNoWarning() = `is`(
    "script, style, $ADULT_BOX, #u-credit-view, .content-warning, .collapsible-block-unfolded-link, .licensebox, .preview, " +
        CREDIT_WINDOW_PARTS,
) || pointsUp()
