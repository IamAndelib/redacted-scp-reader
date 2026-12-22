package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.parser.css.COUNTED
import app.redacted.reader.parser.css.PLACED
import org.jsoup.nodes.Element

/** Boxes that only hold other parts: what is in one the reader knows nothing about is read as it stands. */
internal val GENERAL_BOXES = setOf(
    "section", "article", "aside", "header", "footer", "main", "nav", "figure", "figcaption", "center", "span", "font",
)

/**
 * A box of a kind the reader doesn't know shows what is in it. It is offered from the original when the page moves it
 * out of reading order, or numbers something in it with a counter the reader can't count.
 */
internal fun WikidotParser.generalBox(box: Element): List<Block> =
    if (box.hasAttr(PLACED) || box.selectFirst("[$COUNTED]") != null) offered(box) else blocks(box)
