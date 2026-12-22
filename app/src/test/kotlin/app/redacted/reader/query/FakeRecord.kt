package app.redacted.reader.query

import app.redacted.reader.data.ArchiveView
import app.redacted.reader.data.Opened
import app.redacted.reader.data.ReadingRecord
import app.redacted.reader.model.ObjectClass
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** A record that forgets everything after the test. */
internal class FakeRecord : ReadingRecord {
    override val opened = MutableStateFlow(Opened())
    override val queries = MutableStateFlow(emptyList<String>())
    override val view = MutableStateFlow(ArchiveView.FOLDERS)

    override suspend fun open(slug: String, objectClass: ObjectClass?) = opened.update { Opened(listOf(slug) + (it.last - slug), it.classes + (slug to objectClass)) }

    override suspend fun asked(query: String) = queries.update { listOf(query) + (it - query) }

    override suspend fun forget(query: String) = queries.update { it - query }

    override suspend fun forgetQueries() {
        queries.value = emptyList()
    }

    override suspend fun forgetOpened() {
        opened.value = Opened()
    }

    override suspend fun show(view: ArchiveView) {
        this.view.value = view
    }
}
