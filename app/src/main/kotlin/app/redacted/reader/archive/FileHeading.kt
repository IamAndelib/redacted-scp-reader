package app.redacted.reader.archive

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/** The file's name in bold, and its title when the name is only its number. */
internal fun StackFile.heading(): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(name) }
    if (number != null && title.isNotEmpty()) append(" $title")
}
