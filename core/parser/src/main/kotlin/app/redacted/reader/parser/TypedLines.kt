package app.redacted.reader.parser

import app.redacted.reader.parser.css.ANIMATED
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/** Tags that only give words a look, and breaks. */
private const val LOOKS = "p, strong, em, span, br"

/** The name before a colon: a speaker, or what a form asks. */
private val LABEL = Regex("""^\S+(?:\s\S+){0,2}:""")

/**
 * Puts together the lines of a page that types itself out. Its author cut each paragraph where the wiki's wide page
 * ends a line, and gave every line a box with an animation of its own. A line that stops in the middle of a sentence
 * goes on in the next box, up to the one that ends it. Without such an end they are lines: a chat, a terminal, a form.
 */
internal fun Element.joinTypedLines() = select("div[$ANIMATED]").forEach { box ->
    // One that an earlier box took in is no longer on the page.
    if (box.parent() == null) return@forEach
    val boxes = generateSequence(box) { it.goesOnIn() }.toList()
    if (boxes.last().text().trim().lastOrNull()?.let { it in ".!?…:" } != true) return@forEach
    boxes.drop(1).forEach { next ->
        box.child(0).appendChild(TextNode(" ")).appendChildren(next.child(0).childNodes().toList())
        next.remove()
    }
}

/** The box right after this one, if the sentence goes on there. */
private fun Element.goesOnIn(): Element? {
    val next: Element = nextElementSibling() ?: return null
    val end = text().trim().lastOrNull() ?: return null
    val more = next.text().trim()
    val goesOn = (end.isLetterOrDigit() || end in ",;") && more.firstOrNull()?.isLetterOrDigit() == true && !LABEL.containsMatchIn(more)
    return next.takeIf { goesOn && isTypedLine() && next.isTypedLine() && isRightBefore(next) }
}

/** Whether this box types one paragraph of plain words, with nothing in it that a link leads to or that the page hides. */
private fun Element.isTypedLine(): Boolean = hasAttr(ANIMATED) && ownText().isBlank() && children().size == 1 &&
    child(0).normalName() == "p" && select("*").all { part ->
        (part == this || part.`is`(LOOKS)) && part.attributes().all { it.key == ANIMATED || it.key == "class" || it.key == "style" }
    }

/** Whether no words stand between the two. */
private fun Element.isRightBefore(next: Element) =
    generateSequence<Node>(nextSibling()) { it.nextSibling() }.takeWhile { it != next }.none { it is TextNode && !it.isBlank }
