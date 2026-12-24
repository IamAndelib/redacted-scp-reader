package app.redacted.reader.model

import kotlin.math.roundToInt

private const val WORDS_PER_MINUTE = 240.0

/** How long the article takes to read, at least a minute. */
fun minutes(blocks: List<Block>): Int = minutes(words(blocks))

/** How long it takes to read on from each block, and at the very end. */
fun minutesLeft(blocks: List<Block>): List<Int> =
    blocks.asReversed().runningFold(0) { sum, block -> sum + words(listOf(block)) }.asReversed().map { minutes(it) }

/** The words before each block, and all of them at the end: how far into the article a block is. */
fun wordsBefore(blocks: List<Block>): List<Int> = blocks.runningFold(0) { sum, block -> sum + words(listOf(block)) }

@JvmName("minutesForWords")
internal fun minutes(words: Int) = (words / WORDS_PER_MINUTE).roundToInt().coerceAtLeast(1)

/**
 * How long each of the [sections] of [blocks] takes, up to the next one. Those of an outline: in reading order, each with
 * the way to its block or tab.
 */
fun sectionMinutes(blocks: List<Block>, sections: List<Section>): List<Int> {
    val before = wordsBefore(blocks)
    val starts = sections.map { (_, path) -> before[path.first()] + blocks[path.first()].wordsBefore(path.drop(1)) }
    return starts.zip(starts.drop(1) + before.last()) { start, end -> minutes(end - start) }
}

/** The words in this fold or these tabs before what the [path] inside leads to. */
private fun Block.wordsBefore(path: List<Int>): Int {
    val at = path.firstOrNull() ?: return 0
    val further = path.drop(1)
    return when (this) {
        is Block.Collapsible -> words(blocks.take(at)) + blocks[at].wordsBefore(further)

        is Block.Tabs -> words(tabs.take(at).flatMap { it.blocks }) +
            (further.firstOrNull()?.let { words(tabs[at].blocks.take(it)) + tabs[at].blocks[it].wordsBefore(further.drop(1)) } ?: 0)

        else -> 0
    }
}

internal fun words(blocks: List<Block>): Int = blocks.sumOf { words(it.plainText()) }

/** Letter by letter: a file can have a hundred thousand words, and they are counted while it opens. */
@JvmName("wordsOfText")
private fun words(text: String): Int {
    var count = 0
    var inWord = false
    for (letter in text) {
        val isLetter = !letter.isWhitespace()
        if (isLetter && !inWord) count++
        inWord = isLetter
    }
    return count
}
