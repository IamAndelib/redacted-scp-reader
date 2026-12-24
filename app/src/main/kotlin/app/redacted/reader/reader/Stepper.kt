package app.redacted.reader.reader

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TextSize

/** How much is left of the look of what can't be touched now. */
internal const val FADED = 0.35f

/** A value that is changed one step at a time: its name, minus, how much it is ([shown]) and plus. */
@Composable
internal fun Stepper(name: String, shown: String, canLess: Boolean, canMore: Boolean, onLess: () -> Unit, onMore: () -> Unit) {
    val less = stringResource(R.string.less_of, name)
    val more = stringResource(R.string.more_of, name)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(1f), fontSize = TextSize.PLAIN, lineHeight = 20.sp)
        StepSquare(Glyphs.MINUS, less, canLess, onLess)
        Text(
            shown,
            Modifier.widthIn(min = 44.dp).semantics { contentDescription = "$name $shown" },
            textAlign = TextAlign.Center,
            fontSize = TextSize.PLAIN,
            lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold,
        )
        StepSquare(Glyphs.PLUS, more, canMore, onMore)
    }
}

/** Drawn 40 dp wide; what answers the finger is 48. */
@Composable
private fun StepSquare(glyph: String, said: String, enabled: Boolean, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Box(
        Modifier.size(48.dp).clickable(press, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = said }.alpha(if (enabled) 1f else FADED),
        Alignment.Center,
    ) {
        Box(
            Modifier.size(40.dp).clip(Rounding.Piece).indication(press, LocalIndication.current)
                .border(1.dp, MaterialTheme.colorScheme.outline, Rounding.Piece),
            Alignment.Center,
        ) {
            Glyph(glyph, null, size = 14.dp)
        }
    }
}
