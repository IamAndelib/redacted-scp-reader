package app.redacted.reader.parser

import app.redacted.reader.model.Block
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node

/**
 * A fold made of a list: its links say "show" and "hide", its content box holds the rest. One link alone says both,
 * unless another at the end closes it. What stands beside the box (a page nested too deep to be read as it is) follows.
 */
internal fun WikidotParser.listFold(fold: Element): List<Block> {
    // Only the first links are its own: a fold in it has links too.
    val top = fold.selectFirst(".colmod-link-top")
    val links = top?.select("a").orEmpty().map { it.text().trim() }
    val content: Element = fold.selectFirst(".colmod-content") ?: return listOf(withheld(fold))
    if (links.size !in 1..2) return listOf(withheld(fold))
    val end = content.nextElementSiblings().firstOrNull { it.hasClass("colmod-link-end") }
    val hide = end?.text()?.trim()?.takeIf { links.size == 1 && it.isNotEmpty() && !it.startsWith("{$") } ?: links.last()
    val beside = beside(fold, setOfNotNull(top, content, end)).filterNot { it is Element && it.isListFoldFrame() }
    return listOf(Block.Collapsible(links.first(), hide, blocks(content), fold.loginBefore())) + blocks(beside)
}

/** What is in [box] beside its [parts], however deep they are. */
private fun beside(box: Element, parts: Set<Element>): List<Node> = box.childNodes().flatMap { node ->
    when {
        node in parts -> emptyList()
        node is Element && parts.any { it in node.allElements } -> beside(node, parts)
        else -> listOf(node)
    }
}

/** The empty point that a list fold starts with. */
private fun Element.isListFoldFrame() = normalName() == "ul" && text().trim().let { it.isEmpty() || it == "_" }
