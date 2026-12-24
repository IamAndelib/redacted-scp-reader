package app.redacted.reader.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Where the reader stopped in a file, for the next time. The way there ([path], and the [part] of that block already
 * read) is exact as long as the text is the same, which [print] tells. In another text the [words] that were at the top
 * are looked for, near the [share] of the text they stood at.
 */
@Serializable
data class ReadingMark(
    val path: List<Int>,
    val part: Float,
    val words: String,
    val share: Float,
    val print: Int,
    /** The folds and tabs that were open, as the reading page names them. */
    val folds: List<String> = emptyList(),
    /** Tells whether the file is still built the same way, so that [folds] still name the same parts. Null in older marks. */
    val build: Int? = null,
) {
    fun toJson(): String = ArticleJson.encodeToString(serializer(), this)

    companion object {
        /** Null when [text] isn't a mark. */
        fun fromJson(text: String): ReadingMark? = try {
            ArticleJson.decodeFromString(serializer(), text)
        } catch (_: SerializationException) {
            null
        }
    }
}

/**
 * A place in an article: the way to a block or a tab, how much of it is above, and whether the text is as it was. With
 * other words the file can still be [isSameBuild]: the same folds and tabs in the same places.
 */
data class FoundPlace(val path: List<Int>, val part: Float, val isSameText: Boolean, val isSameBuild: Boolean = isSameText)

/**
 * An article's text in one line, to find a place in it again by its words. It is put together once, which takes a moment
 * on a long page: not for the main thread.
 */
class ArticleText(blocks: List<Block>) {
    /** What one block says by itself, or one tab. A fold says its label: the blocks in it are pieces of their own. */
    private class Piece(val path: List<Int>, val text: String, val start: Int)

    private val pieces = mutableListOf<Piece>()
    private val whole = StringBuilder().apply { addAll(blocks, emptyList()) }.toString()

    /** How many letters it has. */
    val length: Int get() = whole.length

    /** The same for the same text in the same blocks, also after a restart. */
    private val print = pieces.joinToString("\n") { "${it.path} ${it.text}" }.hashCode()

    private val build = blocks.build().hashCode()

    /**
     * Which blocks lie in which, with the names of folds and tabs. A table without any counts as one: the wiki's own
     * lists grow and shuffle.
     */
    private fun List<Block>.build(): String = joinToString(",", "(", ")") { block ->
        when (block) {
            is Block.Collapsible -> "fold " + block.showLabel + block.blocks.build()
            is Block.Tabs -> "tabs " + block.tabs.joinToString("|") { it.title + it.blocks.build() }
            is Block.Table -> if (block.opens()) block.inside.build() else ""
            else -> block.inside.build()
        }
    }

    /** Whether there is a fold or a tab in it. */
    private fun Block.opens(): Boolean = this is Block.Collapsible || this is Block.Tabs || inside.any { it.opens() }

    private fun StringBuilder.addAll(blocks: List<Block>, at: List<Int>) {
        blocks.forEachIndexed { index, block ->
            val path = at + index
            when (block) {
                is Block.Collapsible -> {
                    addPiece(path, block.showLabel)
                    addAll(block.blocks, path)
                }

                is Block.Tabs -> block.tabs.forEachIndexed { tab, (_, inside) -> addPiece(path + tab, inside.plainText()) }

                else -> addPiece(path, block.plainText())
            }
        }
    }

    private fun StringBuilder.addPiece(path: List<Int>, text: String) {
        val line = text.replace(Blank, " ").trim()
        pieces += Piece(path, line, length)
        append(line).append(' ')
    }

    /** Remembers the place [part] into the block or tab at [path]. Null when there is none. */
    fun mark(path: List<Int>, part: Float, folds: List<String> = emptyList()): ReadingMark? {
        val piece = pieces.find { it.path == path } ?: return null
        val at = piece.start + (piece.text.length * part.coerceIn(0f, 1f)).roundToInt()
        // From the start of the word.
        val from = whole.lastIndexOf(' ', at - 1) + 1
        val words = whole.substring(from, (from + QUOTE).coerceAtMost(whole.length)).trim()
        return ReadingMark(path, part, words, from.toFloat() / whole.length, print, folds, build)
    }

    /** Remembers the very end of the text. Null when there is none. */
    fun markLast(folds: List<String>): ReadingMark? = pieces.lastOrNull()?.let { mark(it.path, 1f, folds) }

    /** Where [mark] is now. */
    fun find(mark: ReadingMark): FoundPlace {
        if (mark.print == print) return FoundPlace(mark.path, mark.part, isSameText = true)
        val isSameBuild = mark.build == build
        val half = mark.words.length / 2
        val at = nearest(mark.words, mark.share)
            ?: nearest(mark.words.take(half), mark.share)
            ?: nearest(mark.words.drop(half), mark.share)
            ?: (mark.share * whole.length).toInt()
        val piece = pieces.lastOrNull { it.start <= at } ?: return FoundPlace(emptyList(), 0f, isSameText = false, isSameBuild)
        val part = (at - piece.start).toFloat() / piece.text.length.coerceAtLeast(1)
        return FoundPlace(piece.path, part.coerceIn(0f, 1f), isSameText = false, isSameBuild)
    }

    /** Of all the places that say [words], the one nearest to [share] of the text. A few letters say nothing. */
    private fun nearest(words: String, share: Float): Int? {
        if (words.length < TELLING) return null
        val expected = share * whole.length
        return generateSequence(whole.indexOf(words)) { whole.indexOf(words, it + 1) }.takeWhile { it >= 0 }
            .minByOrNull { abs(it - expected) }
    }

    private companion object {
        val Blank = Regex("\\s+")

        /** About a line and a half of a phone's page. */
        const val QUOTE = 80
        const val TELLING = 12
    }
}
