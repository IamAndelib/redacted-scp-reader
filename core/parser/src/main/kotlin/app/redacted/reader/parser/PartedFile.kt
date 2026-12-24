package app.redacted.reader.parser

import app.redacted.reader.model.Article
import app.redacted.reader.model.ArticleFlag
import app.redacted.reader.model.Block
import app.redacted.reader.model.partLinked
import app.redacted.reader.model.plainText
import org.jsoup.nodes.Element

/** One page of a file: what it says, the numbers of the file's parts it links to, and its last footnote's number. */
internal class PageReading(val article: Article, val leadsTo: Set<Int>, val lastNote: Int)

/**
 * A file that the wiki may give in several parts (`scp-0000`, `scp-0000/offset/1`, …), put together as its pages come.
 * Pages that only offer a choice, or the same words in another look, stay apart: their links lead there.
 */
class PartedFile private constructor(private val slug: String, first: PageReading) {
    private val parts = mutableListOf(first)
    private var ended = false

    /** The part to [add] next, null when the file is whole. */
    val next: Int?
        get() {
            val part = parts.size
            if (ended || part > MOST) return null
            val leads = menu?.let { part in it } ?: (parts.last().leadsTo.filter { it >= part } == listOf(part))
            return part.takeIf { leads }
        }

    /** A first page that lists every part, itself too, offers no choice. */
    private val menu: Set<Int>? = first.leadsTo.takeIf { it.size > 1 && it == (0..it.max()).toSet() }

    /** Adds the page of the [next] part. False when it isn't a complete page. */
    fun add(html: String): Boolean {
        val part = WikiPage().read(html, slug, parts.last().lastNote) ?: return false
        if (isAnotherLook(part.article.blocks)) ended = true else parts += part
        return true
    }

    /** The file as far as it is here. A part that should follow is said to be missing. */
    fun article(): Article {
        val first = parts.first().article
        val missing = next
        if (parts.size == 1 && missing == null) return first
        val articles = parts.map { it.article }
        val count = menu?.size ?: (parts.size + if (missing == null) 0 else 1)
        return first.copy(
            blocks = joined(articles.map { it.blocks }, count) +
                listOfNotNull(missing?.let { Block.Part(it + 1, count, missing = true) }),
            credits = articles.flatMap { it.credits }.distinct(),
            pictureCredits = articles.flatMap { it.pictureCredits }.distinct(),
            previous = articles.firstNotNullOfOrNull { it.previous },
            next = articles.firstNotNullOfOrNull { it.next },
            flags = if (missing == null) first.flags else first.flags + ArticleFlag.PARTIAL,
        )
    }

    private fun isAnotherLook(blocks: List<Block>): Boolean {
        // A picture, or a word or two: nothing to compare.
        val runs = runs(blocks).ifEmpty { return false }
        val known = parts.flatMapTo(mutableSetOf()) { runs(it.article.blocks) }
        return runs.count { it !in known } <= runs.size * if (menu == null) NEW else NEW_IN_MENU
    }

    companion object {
        /** No file has as many: a page that always leads on would never end. */
        private const val MOST = 40

        /** The share of its text a part brings at least: a page restyled or slightly reworded brings a hundredth, a part a third. */
        private const val NEW = 0.15

        /** The same for a part that the first page lists: a hub's parts repeat each other, one of them up to 94 of 100 words. */
        private const val NEW_IN_MENU = 0.02

        /** Null when [html] isn't a complete page. */
        fun start(html: String, slug: String): PartedFile? = WikiPage().read(html, slug)?.let { PartedFile(slug, it) }
    }
}

private val Between = Regex("""[^\p{L}\p{N}]+""")

/** Every three words that follow each other: another word here and there leaves most of them as they were. */
private fun runs(blocks: List<Block>): List<String> =
    blocks.plainText().lowercase().split(Between).filter { it.isNotEmpty() }.windowed(3) { it.joinToString(" ") }

/** The [parts] one after another. The wiki puts the same head and foot on each: the file has them once. */
private fun joined(parts: List<List<Block>>, count: Int): List<Block> {
    val shortest = parts.minOf { it.size }
    val head = (0 until shortest).takeWhile { i -> parts.all { it[i].isAs(parts[0][i]) } }.size
    val foot = (1..shortest - head).takeWhile { i ->
        // Its footnotes are each part's own, also when they read the same.
        parts.all { it[it.size - i].isAs(parts[0][parts[0].size - i]) && it[it.size - i] !is Block.Footnotes }
    }.size
    return parts.flatMapIndexed { i, blocks ->
        val own = blocks.drop(if (i == 0) 0 else head).dropLast(if (i == parts.lastIndex) 0 else foot)
        if (i == 0) own else listOf(Block.Part(i + 1, count)) + own
    }
}

/** The same, or with the same words: a footnote's number in it differs from part to part. */
private fun Block.isAs(other: Block): Boolean =
    this == other || (this::class == other::class && plainText().let { it.isNotBlank() && it == other.plainText() })

/** The numbers of the parts of the file [slug] that [content] links to, where the page shows the link. */
internal fun partsLinked(content: Element, slug: String): Set<Int> = content.select("a[href*=/offset/]")
    .filterNot { link -> link.isHidden() || link.parents().any { it.isHidden() } }
    .mapNotNull { partLinked(it.attr("href"), slug) }.toSet()
