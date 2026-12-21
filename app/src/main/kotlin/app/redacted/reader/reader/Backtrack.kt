package app.redacted.reader.reader

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver

/**
 * A place in an article: the item at the top of the screen, and how much of it is already above it, from 0 to 1.
 * [opened] are folds that a jump away from here opened. They have to close again, or the place isn't the same anymore.
 */
data class Place(val index: Int, val part: Float, val opened: List<String> = emptyList())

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

        /** Places as "index;part;folds", and first how far was read since the jump. */
        val Saver = listSaver<Backtrack, String>(
            save = { track ->
                listOf(track.readOn.toString()) + track.places.map { "${it.index};${it.part};${it.opened.joinToString(",")}" }
            },
            restore = { saved ->
                val places = saved.drop(1).map {
                    val (index, part, opened) = it.split(';')
                    Place(index.toInt(), part.toFloat(), opened.split(',').filter(String::isNotEmpty))
                }
                Backtrack(places).apply { readOn = saved.first().toFloat() }
            },
        )
    }
}
