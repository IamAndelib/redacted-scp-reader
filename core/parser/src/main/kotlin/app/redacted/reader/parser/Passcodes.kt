package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Passcode
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** What was found in a lock's own page starts with this, and its code follows. */
internal const val OPENS_WITH = "code:"

/** The lock's page compares what was typed with the code. */
private val Compared = Regex("""getElementById\(\s*["']pw-field["']\s*\)\.value\s*={2,3}\s*(?:"([^"]*)"|'([^']*)')""")

/** The code that the page of a lock waits for; null when it is no lock. */
internal fun Document.lockCode(): String? =
    select("script").firstNotNullOfOrNull { Compared.find(it.data()) }?.let { it.groupValues[1] + it.groupValues[2] }

/**
 * A part of the page behind a passcode, its words hidden until the lock beside them opens; null when the [box] holds
 * anything else. The lock is a frame: without its page, the code is unknown. What else is in the box, such as a hint, keeps its place.
 */
internal fun WikidotParser.locked(box: Element): List<Block>? {
    val lock: Element = box.children().singleOrNull { it.normalName() == "iframe" && it.hasClass("pass-check") } ?: return null
    val behind: Element = box.children().singleOrNull { it.hasClass("pass-content") } ?: return null
    val found = lock.attr(FOUND)
    val code = if (found.startsWith(OPENS_WITH)) found.removePrefix(OPENS_WITH) else null
    val (above, below) = box.childNodes().filterNot { it === lock || it === behind }.partition { it.siblingIndex() < behind.siblingIndex() }
    return blocks(above) + Block.Collapsible("", "", blocks(behind), passcode = Passcode(code)) + blocks(below)
}
