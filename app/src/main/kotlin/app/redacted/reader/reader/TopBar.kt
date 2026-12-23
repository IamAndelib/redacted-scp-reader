package app.redacted.reader.reader

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.redacted.reader.R
import app.redacted.reader.designsystem.BookFont
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.FolderEdge
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.designsystem.symbol
import app.redacted.reader.liesLow
import app.redacted.reader.model.ClassLabel

/** The edge of the file's folder: the way back, its class and its name. */
@Composable
internal fun TopBar(name: String, label: ClassLabel?, onBack: () -> Unit, onSettings: (() -> Unit)? = null) = FolderEdge(
    label?.main,
    slim = liesLow(),
    end = {
        if (onSettings != null) {
            val settings = stringResource(R.string.reading_settings)
            // Larger than this it would not fit into the button.
            val size = with(LocalDensity.current) { minOf(TextSize.STORY.toPx(), 26.dp.toPx()).toSp() }
            IconButton(onSettings, Modifier.padding(end = 8.dp).semantics { contentDescription = settings }) {
                Text(
                    stringResource(R.string.letters),
                    Modifier.clearAndSetSemantics {
                    },
                    fontFamily = BookFont,
                    fontSize = size,
                    maxLines = 1,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    },
) {
    IconButton(onBack) { Glyph(Glyphs.BACK, stringResource(R.string.back)) }
    if (label != null) Icon(painterResource(label.main.symbol), className(label), Modifier.size(18.dp))
    Text(
        name,
        Modifier.weight(1f, fill = false).padding(end = 4.dp).semantics { heading() }.spokenAs(name),
        fontFamily = FactFont,
        fontSize = TextSize.NAME,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
