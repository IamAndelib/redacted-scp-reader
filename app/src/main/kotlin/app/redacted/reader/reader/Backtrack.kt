package app.redacted.reader.reader

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver

/** A place in an article: the item at the top of the screen, and how much of it is already above it, from 0 to 1. */
data class Place(val index: Int, val part: Float)

/** Where the reader jumped from, to find back. After reading on for a while nobody wants to go back anymore. */
class Backtrack(places: List<Place> = emptyList()) {
    private val places = mutableStateListOf<Place>().apply { addAll(places) }
    private var readOn = 0f
    val canGoBack: Boolean get() = places.isNotEmpty()

    fun jumped(from: Place) {
        if (places.size == MOST) places.removeAt(0)
        places.add(from)
        readOn = 0f
    }

    fun back(): Place? {
        readOn = 0f
        return if (places.isEmpty()) null else places.removeAt(places.lastIndex)
    }

    /** The page moved on by so many [screens]. Moving up is negative and only takes back what was read since the jump. */
    fun read(screens: Float) {
        readOn = (readOn + screens).coerceAtLeast(0f)
        if (readOn >= ENOUGH) places.clear()
    }

    companion object {
        private const val MOST = 20
        private const val ENOUGH = 2f

        val Saver = listSaver<Backtrack, Float>(
            save = { track -> track.places.flatMap { listOf(it.index.toFloat(), it.part) } },
            restore = { saved -> Backtrack(saved.chunked(2) { (index, part) -> Place(index.toInt(), part) }) },
        )
    }
}
