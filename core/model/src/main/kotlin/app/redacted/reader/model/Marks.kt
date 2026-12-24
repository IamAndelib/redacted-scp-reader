package app.redacted.reader.model

/** A mark's name, and the way to the first words that carry it. */
private typealias MarkedPlace = Pair<String, List<Int>>

/**
 * The marks that links of this page lead to, each with the way to its words, as in [Section.path]. The start of a page
 * behind a tab is that tab. What lies in a table, a footnote or a clipping is found by the whole of it.
 */
fun List<Block>.marks(): Map<String, List<Int>> = buildMap { markedIn(emptyList()).forEach { (mark, place) -> putIfAbsent(mark, place) } }

private fun List<Block>.markedIn(above: List<Int>): Sequence<MarkedPlace> =
    asSequence().flatMapIndexed { index, block -> block.marked(above + index) }

private fun Block.marked(here: List<Int>): Sequence<MarkedPlace> =
    ownWords().everySpan().filterIsInstance<Span.Text>().flatMap { it.marks }.map { it to here } + when (this) {
        is Block.Collapsible -> blocks.markedIn(here)
        is Block.Quote -> blocks.markedIn(here)
        is Block.Notice -> blocks.markedIn(here)
        is Block.Framed -> blocks.markedIn(here)
        is Block.ListBlock -> items.markedInParts(here)
        is Block.Tabs -> tabs.map { it.blocks }.markedInParts(here).map { (mark, place) -> mark to place.orItsTab(here.size) }
        is Block.Table -> rows.flatten().markedWithin(here) { it.blocks }
        is Block.Footnotes -> notes.markedWithin(here) { it.more }
        is Block.Clipping -> body.markedIn(emptyList()).map { (mark, _) -> mark to here }
        else -> emptySequence()
    }

private fun List<List<Block>>.markedInParts(here: List<Int>): Sequence<MarkedPlace> =
    asSequence().flatMapIndexed { part, blocks -> blocks.markedIn(here + part) }

private fun <T> List<T>.markedWithin(here: List<Int>, blocks: (T) -> List<Block>): Sequence<MarkedPlace> =
    asSequence().flatMap { blocks(it).markedIn(emptyList()) }.map { (mark, _) -> mark to here }

/** The first block behind a tab, [depth] steps down, is the tab itself. */
private fun List<Int>.orItsTab(depth: Int) = if (drop(depth + 1) == listOf(0)) dropLast(1) else this
