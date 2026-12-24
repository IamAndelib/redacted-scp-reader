package app.redacted.reader.reader

import app.redacted.reader.data.PagesOpened
import app.redacted.reader.data.Progress
import app.redacted.reader.data.ReadingRecord
import app.redacted.reader.model.Article
import app.redacted.reader.model.ArticleFlag
import app.redacted.reader.model.ArticleText
import app.redacted.reader.model.ReadingMark
import app.redacted.reader.model.minutes
import app.redacted.reader.model.minutesLeft
import app.redacted.reader.model.outline
import app.redacted.reader.model.readShare
import app.redacted.reader.model.tabPages
import app.redacted.reader.model.unopened
import app.redacted.reader.model.wordsBefore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Where a file that was started opens again: the way to a block or a tab, the part of it above, and what was open. */
data class Resume(val path: List<Int>, val part: Float, val folds: List<String>, val minutesLeft: Int)

/** What is at the top of the screen. An empty [path] is the file's head, above its text. */
data class ReachedPlace(val path: List<Int>, val part: Float, val folds: List<String>, val isAtEnd: Boolean) {
    /** Nothing of the text is above the screen. */
    val isAtStart get() = part == 0f && path.all { it == 0 }
}

/** Puts on the record how far the reader is in the file [slug], and finds the place again in its text as it is now. */
internal class ReadingProgress(private val record: ReadingRecord, private val background: Background, private val slug: String) {
    private class Text(article: Article) {
        val words = ArticleText(article.blocks)
        val left = minutesLeft(article.blocks)
        val sections = outline(article.blocks)
        val pages = tabPages(article.blocks)
        val before = wordsBefore(article.blocks)

        /** The end of a file with a part missing isn't its end. */
        val isWhole = ArticleFlag.PARTIAL !in article.flags
    }

    private val lock = Mutex()
    private var article: Article? = null

    /** Put together when it is first needed: a file that is opened for the first time doesn't wait for it. */
    private var prepared: Text? = null

    /**
     * What share of the text was above the screen when its end was reached, null before that. Someone who looks back a
     * little afterwards has finished it all the same.
     */
    private var endedAt: Float? = null

    /** Null for a file that wasn't started, or was finished. */
    suspend fun resume(article: Article): Resume? = lock.withLock {
        this.article = article
        prepared = null
        record.mark(slug)?.let { mark -> resume(mark, text(article)) }
    }

    private suspend fun resume(mark: ReadingMark, text: Text): Resume? {
        val found = withContext(background.dispatcher) { text.words.find(mark) }
        if (found.path.isEmpty()) return null
        val folds = if (found.isSameText) mark.folds else foldsAround(found.path)
        return Resume(found.path, found.part, folds, text.left[found.path.first()])
    }

    private suspend fun text(article: Article) = prepared ?: withContext(background.dispatcher) { Text(article) }.also { prepared = it }

    /** Notes that the reader got to [place]; the very top isn't noted, so a look back there loses nothing. */
    suspend fun reached(place: ReachedPlace) {
        // Back at the top nothing is read again yet: the place from before stays.
        if (!place.isAtEnd && place.isAtStart) return
        lock.withLock { article?.let { note(place, text(it)) } }
    }

    private suspend fun note(place: ReachedPlace, text: Text) {
        val mark = withContext(background.dispatcher) { text.words.mark(place.path, place.part, place.folds) }
        val share = mark?.share ?: 0f
        val folds = Folds.of(place.folds)
        val unopened = text.pages.unopened(folds::isSeen)
        val isAtEnd = place.isAtEnd && text.isWhole
        // What was never opened isn't read, wherever the reader is.
        val opened = readShare(text.before, unopened, text.before.lastIndex, 0f)
        val percent = ((if (isAtEnd) opened else minOf(share, opened)) * 100).toInt()
        endedAt = if (isAtEnd && unopened.isEmpty()) share else endedAt?.takeIf { (it - share) * text.words.length <= LOOK_BACK }
        if (endedAt != null) {
            record.read(slug, Progress.Finished, null)
        } else if (mark != null) {
            val block = place.path.first()
            // In steps: the record is written again only when it says something new.
            val step = (percent / STEP * STEP).coerceAtLeast(1)
            val pages = PagesOpened(text.pages.count { folds.isSeen(it.path) }, text.pages.size).takeIf { isAtEnd && unopened.isNotEmpty() }
            val left = if (pages == null) text.left[block] else unopened.minutes()
            record.read(slug, Progress(step, left, text.sections.at(block)?.title, pages), mark)
        }
    }

    private companion object {
        /** About a screen of text, in letters. */
        const val LOOK_BACK = 1200
        const val STEP = 5
    }
}
