package app.redacted.reader.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.beforeLocks
import app.redacted.reader.model.lockedNotes

/** What the reader may know of a file by now: its [blocks], empty where a lock is closed, and the [lockedNotes] that belong there. */
internal class Known(val blocks: List<Block>, val lockedNotes: Set<Int> = emptySet())

/** The footnotes that stay redacted, as the part they belong to is still locked. */
internal val LocalLockedNotes = compositionLocalOf { emptySet<Int>() }

/** The outline, the pictures full screen and the footnotes tell no more than this, so none of them gives a lock away. */
@Composable
internal fun known(article: Article, folds: Folds): Known {
    val whole = remember(article) { Known(article.blocks) }
    // Few files have a lock; the others needn't be gone through again with every fold.
    val locks = remember(article) { article.blocks.beforeLocks { false } != article.blocks }
    if (!locks) return whole
    val known by remember(article, folds) {
        derivedStateOf { Known(article.blocks.beforeLocks(folds::isOpen), article.blocks.lockedNotes(folds::isOpen)) }
    }
    return known
}
