package app.redacted.reader.archive

import androidx.compose.runtime.staticCompositionLocalOf
import app.redacted.reader.data.Opened

/** What the archive knows of the files that a page names. Nothing, until it has been read. */
internal val LocalStacks = staticCompositionLocalOf { Stacks(emptyMap(), Opened()) { null } }
