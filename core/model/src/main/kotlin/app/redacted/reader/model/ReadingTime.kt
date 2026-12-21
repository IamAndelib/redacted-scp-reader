package app.redacted.reader.model

import kotlin.math.roundToInt

private const val WORDS_PER_MINUTE = 240.0
private val Blank = Regex("\\s+")

/** How long the article takes to read, at least a minute. */
fun minutes(blocks: List<Block>): Int = minutes(words(blocks))

/** How long it takes to read on from each block, and at the very end. */
fun minutesLeft(blocks: List<Block>): List<Int> =
    blocks.asReversed().runningFold(0) { sum, block -> sum + words(listOf(block)) }.asReversed().map { minutes(it) }

/** The words before each block, and all of them at the end: how far into the article a block is. */
fun wordsBefore(blocks: List<Block>): List<Int> = blocks.runningFold(0) { sum, block -> sum + words(listOf(block)) }

@JvmName("minutesForWords")
private fun minutes(words: Int) = (words / WORDS_PER_MINUTE).roundToInt().coerceAtLeast(1)

private fun words(blocks: List<Block>): Int = blocks.sumOf { block ->
    when (block) {
        is Block.Heading -> words(block.spans.plainText())
        is Block.Paragraph -> words(block.spans.plainText())
        is Block.Image -> words(block.caption.plainText())
        is Block.Quote -> words(block.blocks)
        is Block.ListBlock -> block.items.sumOf(::words)
        is Block.Table -> block.rows.sumOf { row -> row.sumOf { words(it.blocks) } }
        is Block.Collapsible -> words(block.blocks)
        is Block.Tabs -> block.tabs.sumOf { words(it.blocks) }
        is Block.Code -> words(block.text)
        is Block.Footnotes -> block.notes.sumOf { words(it.spans.plainText()) }
        is Block.Log -> words(block.plainText())
        is Block.Clipping -> words(block.headText()) + words(block.body)
        Block.Divider, is Block.Unsupported, is Block.ClassBar, is Block.Video -> 0
    }
}

@JvmName("wordsOfText")
private fun words(text: String): Int = text.split(Blank).count { it.isNotEmpty() }
