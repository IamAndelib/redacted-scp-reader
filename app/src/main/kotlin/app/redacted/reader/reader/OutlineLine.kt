package app.redacted.reader.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.TextSize

/** Where the page has its table of contents: opens the outline, as the bar below the page does. */
@Composable
internal fun OutlineLine(sections: Int, onOutline: () -> Unit, modifier: Modifier = Modifier) = DisableSelection {
    // The words stand at the text's edge; the room beside them that answers a touch reaches past it.
    Row(modifier.offset(x = -LINK_SIDE), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        TextAction(stringResource(R.string.outline), onOutline, glyph = Glyphs.LIST)
        if (sections > 0) {
            Text(
                pluralStringResource(R.plurals.sections, sections, sections),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FactFont,
                fontSize = TextSize.FINE,
            )
        }
    }
}
