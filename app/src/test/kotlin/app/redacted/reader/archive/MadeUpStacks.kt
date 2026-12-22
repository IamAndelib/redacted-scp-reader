package app.redacted.reader.archive

import app.redacted.reader.data.Opened
import app.redacted.reader.model.ListedFile
import app.redacted.reader.model.ObjectClass

private val Titles = listOf("The Humming Shed", "Lamp", "A Door With No Other Side", "Kettle of Fog", "Orchard")

/** An archive with made-up titles: every fifth number has one of ten classes, 003 is unassigned. */
internal fun madeUpStacks(vararg opened: String, listed: Boolean = true) = Stacks(
    if (listed) (1..9999).associateWith { ListedFile(it, Titles[it % Titles.size], written = it != 3) } else emptyMap(),
    Opened(opened.toList(), opened.associateWith { null }),
) { number -> ObjectClass.entries[number * 7 % ObjectClass.entries.size].takeIf { number % 9 != 0 } }
