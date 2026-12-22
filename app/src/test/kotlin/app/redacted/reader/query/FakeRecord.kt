package app.redacted.reader.query

import app.redacted.reader.data.ArchiveView
import app.redacted.reader.data.LogEntry
import app.redacted.reader.data.Opened
import app.redacted.reader.data.Progress
import app.redacted.reader.data.ReadingRecord
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.ReadingMark
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** A record that forgets everything after the test. */
internal class FakeRecord : ReadingRecord {
    override val opened = MutableStateFlow(Opened())
    override val queries = MutableStateFlow(emptyList<String>())
    override val view = MutableStateFlow(ArchiveView.FOLDERS)

    override val log = MutableStateFlow(emptyList<LogEntry>())
    private val marks = mutableMapOf<String, ReadingMark>()

    override suspend fun mark(slug: String) = marks[slug]

    override suspend fun read(slug: String, progress: Progress, mark: ReadingMark?) {
        if (mark == null) marks -= slug else marks[slug] = mark
        log.update { files -> files.map { if (it.slug == slug) it.copy(progress = progress) else it } }
    }

    override suspend fun open(slug: String, objectClass: ObjectClass?) {
        log.update { files -> listOf(LogEntry(slug, objectClass, 0, files.find { it.slug == slug }?.progress)) + files.filter { it.slug != slug } }
        opened.update { Opened(listOf(slug) + (it.last - slug), it.classes + (slug to objectClass)) }
    }

    override suspend fun asked(query: String) = queries.update { listOf(query) + (it - query) }

    override suspend fun forget(query: String) = queries.update { it - query }

    override suspend fun forgetQueries() {
        queries.value = emptyList()
    }

    override suspend fun forgetOpened() {
        opened.value = Opened()
        log.value = emptyList()
        marks.clear()
    }

    override suspend fun show(view: ArchiveView) {
        this.view.value = view
    }
}
