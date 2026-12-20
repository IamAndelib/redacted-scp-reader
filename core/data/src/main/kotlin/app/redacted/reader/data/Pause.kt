package app.redacted.reader.data

import okhttp3.Response

/** Leaves a server alone for a while after it was overloaded. [clock] counts milliseconds. */
internal class Pause(private val clock: () -> Long) {
    @Volatile
    private var until = Long.MIN_VALUE
    val isOn: Boolean get() = clock() < until

    /** For as long as the server asks, up to ten minutes. */
    fun after(response: Response) {
        if (response.code != 429 && response.code < 500) return
        val asked = response.header("Retry-After")?.trim()?.toLongOrNull() ?: secondsUntilDate(response)
        until = clock() + (asked?.coerceIn(0, MAX_SECONDS) ?: SECONDS) * 1000
    }

    /** The server may also name a time. Its own clock counts, as the phone's can be wrong. */
    private fun secondsUntilDate(response: Response): Long? {
        val end = response.headers.getDate("Retry-After") ?: return null
        val now = response.headers.getDate("Date") ?: return null
        return (end.time - now.time) / 1000
    }

    private companion object {
        const val SECONDS = 30L
        const val MAX_SECONDS = 600L
    }
}
