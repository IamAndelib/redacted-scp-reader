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

private fun words(blocks: List<Block>): Int = blocks.sumOf { words(it.plainText()) }

@JvmName("wordsOfText")
private fun words(text: String): Int = text.split(Blank).count { it.isNotEmpty() }
