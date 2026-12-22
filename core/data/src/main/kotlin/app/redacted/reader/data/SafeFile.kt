package app.redacted.reader.data

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream

/**
 * Replaces this file with what [write] writes. It is written beside it first: when the phone is full, or the app or the
 * phone stops halfway, the old file is still there, whole. False when nothing changed.
 */
internal fun File.replaceSafely(write: (OutputStream) -> Unit): Boolean {
    val new = File(parentFile, "$name.new")
    val isReplaced = try {
        FileOutputStream(new).use {
            write(it)
            it.fd.sync()
        }
        new.renameTo(this)
    } catch (_: IOException) {
        false
    }
    if (!isReplaced) new.delete()
    return isReplaced
}
