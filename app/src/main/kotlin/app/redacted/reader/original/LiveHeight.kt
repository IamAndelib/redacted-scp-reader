package app.redacted.reader.original

/** How many times in a row a page may ask for the same bit more before it counts as one that only follows its frame. */
private const val PATIENCE = 4

/**
 * How high the frame of a program is, as high as the page in it says it needs, up to [most]. A page that is always a
 * little higher than its frame would make it grow without end: it gets no more after a few times.
 */
internal class LiveHeight(start: Int, private val least: Int, private val most: Int) {
    var now = start.coerceIn(least, most)
        private set
    private var lastMore = 0
    private var again = 0

    /** The page now needs [needed]. */
    fun ask(needed: Int) {
        val more = needed - now
        if (needed <= 0 || more == 0) return
        again = if (more == lastMore) again + 1 else 0
        lastMore = more
        if (again < PATIENCE) now = needed.coerceIn(least, most)
    }
}
