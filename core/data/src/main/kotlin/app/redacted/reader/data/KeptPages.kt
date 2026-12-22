package app.redacted.reader.data

import app.redacted.reader.model.isSlug
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** A page as the wiki sent it, and when, in milliseconds. */
internal class KeptPage(val slug: String, val html: String, val time: Long)

/**
 * The wiki's pages on the phone, in [folder]. They are kept as they came, so a later version of the app reads old ones
 * as well as new ones. [clock] is the time of day in milliseconds. Every function reads or writes files.
 */
internal class KeptPages(folder: () -> File, private val clock: () -> Long) {
    private val folder by lazy { folder().apply { mkdirs() } }

    /** Null when there is none, or, with the file gone, when it can't be read. */
    @Synchronized
    fun read(asked: String): KeptPage? {
        // It becomes the name of a file.
        if (!isSlug(asked)) return null
        val slug = forwarded(asked)
        val file = page(slug)
        return try {
            if (!file.exists()) return null
            KeptPage(slug, GZIPInputStream(file.inputStream()).use { it.reader().readText() }, file.lastModified())
        } catch (_: IOException) {
            file.delete()
            null
        }
    }

    /** Keeps the page [slug], which the wiki also gives for the address [asked]. */
    @Synchronized
    fun write(asked: String, slug: String, html: String) {
        replace(page(slug)) { file ->
            GZIPOutputStream(file).run {
                write(html.toByteArray())
                // Not closed here: the file still has to reach the disk.
                finish()
            }
        }
        if (asked != slug) replace(forward(asked)) { it.write(slug.toByteArray()) }
    }

    /** Whether the text changed since the reader last had it. */
    fun isRevised(slug: String): Boolean = revision(slug).exists()

    fun markRevised(slug: String, revised: Boolean) {
        try {
            if (revised) revision(slug).createNewFile() else revision(slug).delete()
        } catch (_: IOException) {
            // A full phone: the text is newer all the same.
        }
    }

    private fun forwarded(asked: String): String = try {
        forward(asked).takeIf { it.exists() }?.readText()?.takeIf(::isSlug) ?: asked
    } catch (_: IOException) {
        asked
    }

    /** Written beside the old file first: a phone that is full or goes off halfway still has the old one, whole. */
    private fun replace(file: File, write: (OutputStream) -> Unit) {
        val new = File(folder, "${file.name}.new")
        try {
            FileOutputStream(new).use {
                write(it)
                it.fd.sync()
            }
            if (new.renameTo(file)) file.setLastModified(clock()) else new.delete()
        } catch (_: IOException) {
            new.delete()
        }
    }

    private fun page(slug: String) = File(folder, "$slug.html.gz")

    private fun forward(asked: String) = File(folder, "$asked.to")

    private fun revision(slug: String) = File(folder, "$slug.revised")
}
