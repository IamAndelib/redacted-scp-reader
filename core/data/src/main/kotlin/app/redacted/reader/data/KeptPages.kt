package app.redacted.reader.data

import app.redacted.reader.model.isSlug
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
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

    /** Keeps the page [slug], which the wiki also gives for the address [asked]. False when the phone has no room for it. */
    @Synchronized
    fun write(asked: String, slug: String, html: String): Boolean {
        val small = ByteArrayOutputStream().apply { GZIPOutputStream(this).use { it.write(html.toByteArray()) } }
        val isKept = page(slug).replaceSafely { small.writeTo(it) }
        if (isKept) page(slug).setLastModified(clock())
        // An address that led elsewhere before can have a page of its own by now.
        if (asked != slug) forward(asked).replaceSafely { it.write(slug.toByteArray()) } else forward(asked).delete()
        return isKept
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

    private fun page(slug: String) = File(folder, "$slug.html.gz")

    private fun forward(asked: String) = File(folder, "$asked.to")

    private fun revision(slug: String) = File(folder, "$slug.revised")
}
