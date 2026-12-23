package app.redacted.reader.archive

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.redacted.reader.R
import app.redacted.reader.model.fileNumber
import app.redacted.reader.model.numberText
import app.redacted.reader.reader.title

/** SCP-002, or the name of a page without a number. */
internal val StackFile.name get() = number?.let { "SCP-${numberText(it)}" } ?: title

/** The number written on a file, also when its address doesn't tell it. Null for a page that goes by a name. */
internal val StackFile.mark: String? get() = fileNumber(slug) ?: number?.let(::numberText)

/** What a screen reader says: the parts that are known, in the order they are looked for. */
@Composable
internal fun said(file: StackFile): String {
    if (!file.written) return "${file.name}, ${stringResource(R.string.unassigned)}"
    return listOfNotNull(
        file.name,
        file.calledToo,
        file.objectClass?.let { stringResource(it.title) },
        file.site,
        if (file.opened) stringResource(R.string.file_opened) else null,
    ).joinToString()
}
