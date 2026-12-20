package app.redacted.reader.reader

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow

/** Which folds of an article are open. A fold is known by the way to it: its place in the article, then in each fold. */
class Folds(open: List<String> = emptyList()) {
    private val open = mutableStateListOf<String>().apply { addAll(open) }
    private var target by mutableStateOf<List<Int>?>(null)
    private var onFound: (Float) -> Unit = {}

    fun isOpen(path: List<Int>) = path.key() in open

    fun turn(path: List<Int>) {
        if (!open.remove(path.key())) open.add(path.key())
    }

    /**
     * Opens every fold on the way to [path] and returns the ones that were closed. [onFound] gets its height on the screen
     * as soon as it is drawn.
     */
    fun reveal(path: List<Int>, onFound: (Float) -> Unit): List<String> {
        val closed = (1..path.size).map { path.take(it).key() }.filterNot(open::contains)
        open.addAll(closed)
        this.onFound = onFound
        target = path.takeIf { it.size > 1 }
        return closed
    }

    fun close(folds: List<String>) {
        open.removeAll(folds)
    }

    fun mark(path: List<Int>): Modifier = if (target != path) Modifier else Modifier.onGloballyPositioned {
        if (target == path) {
            target = null
            onFound(it.positionInWindow().y)
        }
    }

    private fun List<Int>.key() = joinToString(".")

    companion object {
        val Saver = listSaver<Folds, String>(save = { it.open.toList() }, restore = { Folds(it) })
    }
}

val LocalFolds = compositionLocalOf { Folds() }

/** The way to the block that is being drawn. */
val LocalPath = compositionLocalOf { emptyList<Int>() }
