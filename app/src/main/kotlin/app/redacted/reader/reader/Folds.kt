package app.redacted.reader.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow

/**
 * Which folds of an article are open, which tab of each row of tabs is chosen, and which were seen. A fold is known by the way to it: its
 * place in the article, then in each fold or tab.
 */
class Folds(open: List<String> = emptyList(), tabs: Map<String, Int> = emptyMap(), seen: List<String> = emptyList()) {
    private val open = mutableStateListOf<String>().apply { addAll(open) }
    private val tabs = mutableStateMapOf<String, Int>().apply { putAll(tabs) }
    private val seen = mutableStateListOf<String>().apply { addAll(seen) }

    /** The chosen tab of the tabs at [path]; the first until one is chosen. */
    fun tab(path: List<Int>): Int = tabs[path.key()] ?: 0

    fun choose(path: List<Int>, tab: Int) {
        tabs[path.key()] = tab
    }

    /** Whether the page behind a tab, at [path], was ever on the screen. */
    fun isSeen(path: List<Int>) = path.key() in seen

    fun see(path: List<Int>) {
        if (!isSeen(path)) seen.add(path.key())
    }

    private var target by mutableStateOf<List<Int>?>(null)
    private var onFound: (Float) -> Unit = {}

    fun isOpen(path: List<Int>) = path.key() in open

    fun turn(path: List<Int>) {
        if (!open.remove(path.key())) open.add(path.key())
    }

    /**
     * Opens every fold on the way to [path], and returns what [close] needs to undo it: the ones that were closed, and the tabs
     * that were chosen. [onFound] gets its height on the screen
     * as soon as it is drawn.
     */
    fun reveal(path: List<Int>, onFound: (Float) -> Unit): List<String> {
        val closed = (1..path.size).map { path.take(it).key() }.filterNot(open::contains)
        open.addAll(closed)
        // Where the way goes through tabs, the next step is the tab to choose. Other steps don't read it.
        val ways = (1 until path.size).map { path.take(it) to path[it] }
        val turned = ways.filter { (way, tab) -> tab(way) != tab }.map { (way, _) -> tabWord(way.key(), tab(way)) }
        ways.forEach { (way, tab) -> choose(way, tab) }
        find(path, onFound)
        return closed + turned
    }

    /** [onFound] gets the height on the screen of the block at [path], when it isn't one of the page's own, as soon as it is drawn. */
    fun find(path: List<Int>, onFound: (Float) -> Unit) {
        this.onFound = onFound
        target = path.takeIf { it.size > 1 }
    }

    /** Undoes what [reveal] said it did. */
    fun close(changes: List<String>) {
        val (turned, opened) = changes.partition { it.startsWith(TAB) }
        open.removeAll(opened)
        tabs.putAll(chosenTabs(turned))
    }

    fun mark(path: List<Int>): Modifier = if (target != path) {
        Modifier
    } else {
        Modifier.onGloballyPositioned {
            if (target == path) {
                target = null
                onFound(it.positionInWindow().y)
            }
        }
    }

    /** What is open and chosen, to be kept. */
    internal fun saved(): List<String> = open.toList() + tabs.map { (key, tab) -> tabWord(key, tab) } + seen.map { SEEN + it }

    companion object {
        val Saver = listSaver<Folds, String>(
            save = { it.saved() },
            restore = ::of,
        )

        /** The folds that [saved] has put into words. */
        internal fun of(saved: List<String>): Folds {
            val (seen, others) = saved.partition { it.startsWith(SEEN) }
            val (tabs, open) = others.partition { it.startsWith(TAB) }
            return Folds(open, chosenTabs(tabs), seen.map { it.removePrefix(SEEN) })
        }
    }
}

private const val TAB = "tab:"
private const val SEEN = "seen:"

/** The row of tabs [key] showing [tab], as it is kept; [Folds.of] reads it. */
private fun tabWord(key: String, tab: Int) = "$TAB$key=$tab"

/** The other way round: the tab each of [words] chooses, by where it is. */
private fun chosenTabs(words: List<String>): Map<String, Int> =
    words.associate { it.removePrefix(TAB).substringBefore('=') to (it.substringAfter('=').toIntOrNull() ?: 0) }

private fun List<Int>.key() = joinToString(".")

/** The folds and tabs that have to be open to see the block at [path], as [Folds.saved] names them. */
internal fun foldsAround(path: List<Int>): List<String> =
    (1 until path.size).flatMap { listOf(path.take(it).key(), tabWord(path.take(it).key(), path[it])) }

/** The article's folds. Null outside an article: each fold and row of tabs there keeps its own, see [currentFolds]. */
val LocalFolds = compositionLocalOf<Folds?> { null }

/** The article's folds, or ones of this place alone: one default for everything would carry choices between pages. */
@Composable
fun currentFolds(): Folds = LocalFolds.current ?: remember { Folds() }

/** The way to the block that is being drawn. */
val LocalPath = compositionLocalOf { emptyList<Int>() }
