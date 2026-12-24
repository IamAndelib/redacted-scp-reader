package app.redacted.reader.data

import app.redacted.reader.model.ObjectClass

/** How many of the pages behind a file's tabs were opened. */
data class PagesOpened(val opened: Int, val all: Int)

/**
 * How far the reader is in a file: in which [section], with how many minutes left, and the part read of a hundred.
 * [pages] is there once they reached the end with pages left behind its tabs.
 */
data class Progress(val percent: Int, val minutesLeft: Int, val section: String? = null, val pages: PagesOpened? = null) {
    val isFinished get() = percent >= FINISHED

    companion object {
        private const val FINISHED = 100
        val Finished = Progress(FINISHED, 0)
    }
}

/**
 * A file on the reader's log. [time] is when it was last opened, in milliseconds; null for one opened before the app
 * noted that. [progress] is null while only its summary was looked at.
 */
data class LogEntry(val slug: String, val objectClass: ObjectClass?, val time: Long? = null, val progress: Progress? = null)

/** An entry as it is saved, on one line. */
internal fun LogEntry.line(): String = listOf(
    slug,
    objectClass?.name,
    time,
    progress?.percent,
    progress?.minutesLeft,
    progress?.section?.replace(Spaces, " "),
    progress?.pages?.opened,
    progress?.pages?.all,
).joinToString("\t") { it?.toString().orEmpty() }

/** What an older version saved has fewer parts. */
internal fun logEntry(line: String): LogEntry {
    val parts = line.split('\t')
    val (percent, minutes, opened, all) = listOf(3, 4, 6, 7).map { parts.getOrNull(it)?.toIntOrNull() }
    val pages = if (opened == null || all == null) null else PagesOpened(opened, all)
    return LogEntry(
        parts[0],
        ObjectClass.entries.find { it.name == parts.getOrNull(1) },
        parts.getOrNull(2)?.toLongOrNull(),
        if (percent == null || minutes == null) null else Progress(percent, minutes, parts.getOrNull(5)?.takeIf { it.isNotEmpty() }, pages),
    )
}

internal val Spaces = Regex("""\s+""")
