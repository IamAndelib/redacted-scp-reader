package app.redacted.reader.room

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.designsystem.ViewerInk
import app.redacted.reader.designsystem.ViewerQuiet
import app.redacted.reader.designsystem.ViewerWords

/** ✕, what fills the screen and whose, and at the end what [more] there is (the turn mark). */
@Composable
internal fun RoomBar(kind: String, name: String, onClose: () -> Unit, more: @Composable () -> Unit) =
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClose) { Glyph(Glyphs.CLOSE, stringResource(R.string.close), color = ViewerInk) }
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            Text(kind, color = ViewerQuiet, fontFamily = FactFont, fontSize = TextSize.FINE, letterSpacing = 1.sp)
            Text(name, color = ViewerWords, fontFamily = FactFont, fontSize = TextSize.PLAIN)
        }
        more()
    }
