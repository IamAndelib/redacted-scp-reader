package app.redacted.reader.archive

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.redacted.reader.R
import app.redacted.reader.model.fileNumber
import app.redacted.reader.model.numberText
import app.redacted.reader.reader.title

/** SCP-002, or the name of a page without a number. */
internal val StackFile.name get() = mark?.let { "SCP-$it" } ?: title

/** The number written on a file, also when its address doesn't tell it. Null for a page that goes by a name. */
internal val StackFile.mark: String? get() = fileNumber(slug) ?: number?.let(::numberText)

/** What a numbered file is called beside its number, once that is known. A page that goes by a name has only that. */
internal val StackFile.calledToo: String? get() = title.takeIf { mark != null && it.isNotEmpty() && it != name }

/** A joke borrows the number of a file, or takes one of its own, and has a J after it. */
internal val StackFile.isJoke get() = mark?.endsWith("-J") == true

/** What a screen reader says: the parts that are known, in the order they are looked for. */
@Composable
internal fun said(file: StackFile): String {
    if (!file.written) return "${file.name}, ${stringResource(R.string.unassigned)}"
    return listOfNotNull(
        file.name,
        file.calledToo,
        if (file.isJoke) stringResource(R.string.joke_file) else null,
        file.objectClass?.let { stringResource(it.title) },
        file.site,
        if (file.opened) stringResource(R.string.file_opened) else null,
    ).joinToString()
}
