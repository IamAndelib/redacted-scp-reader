package app.redacted.reader.archive

import androidx.compose.runtime.compositionLocalOf
import app.redacted.reader.data.Opened

/** What the archive knows of the files that a page names. Nothing, until it has been read. */
internal val LocalStacks = compositionLocalOf { Stacks(emptyMap(), Opened()) { null } }
