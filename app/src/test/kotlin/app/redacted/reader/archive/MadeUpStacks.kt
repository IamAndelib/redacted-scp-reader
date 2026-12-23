package app.redacted.reader.archive

import app.redacted.reader.data.Opened
import app.redacted.reader.model.ListedFile
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.numberText

private val Titles = listOf("The Humming Shed", "Lamp", "A Door With No Other Side", "Kettle of Fog", "Orchard")

internal val MadeUpJokes = List(12) { ListedFile(it * 97 + 5, Titles[it % Titles.size], slug = "scp-${numberText(it * 97 + 5)}-j") } +
    ListedFile(12954, "Lamp Lamp", slug = "scp-12954-j")

/** An archive with made-up titles: every fifth number has one of ten classes, 003 is unassigned. */
internal fun madeUpStacks(vararg opened: String, listed: Boolean = true, jokes: List<ListedFile> = emptyList()) = Stacks(
    if (listed) (1..9999).associateWith { ListedFile(it, Titles[it % Titles.size], written = it != 3) } else emptyMap(),
    Opened(opened.toList(), opened.associateWith { null }),
    jokes = jokes,
) { number -> ObjectClass.entries[number * 7 % ObjectClass.entries.size].takeIf { number % 9 != 0 } }
