package app.redacted.reader.data

import app.redacted.reader.model.ReadingMark
import app.redacted.reader.model.isSlug
import java.io.File
import java.io.IOException

/** Where the reader stopped in the files they haven't finished, a small file for each in [folder]. */
internal class KeptMarks(folder: () -> File) {
    private val folder by lazy { folder().apply { mkdirs() } }

    @Synchronized
    fun read(slug: String): ReadingMark? = try {
        file(slug)?.takeIf { it.exists() }?.let { ReadingMark.fromJson(it.readText()) }
    } catch (_: IOException) {
        null
    }

    /** Null when the file is finished: there is nothing to go on with. */
    @Synchronized
    fun write(slug: String, mark: ReadingMark?) {
        val file = file(slug) ?: return
        if (mark == null) file.delete() else file.replaceSafely { it.write(mark.toJson().toByteArray()) }
    }

    @Synchronized
    fun forgetAll() {
        folder.listFiles()?.forEach { it.delete() }
    }

    private fun file(slug: String) = if (isSlug(slug)) File(folder, "$slug.json") else null
}
