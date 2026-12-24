package app.redacted.reader.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import app.redacted.reader.afterTouch
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.litLink
import kotlin.math.max

/** Marks every text action, so a test can find them all. */
internal const val TEXT_ACTION = "text-action"

/**
 * Words that do something (Access original, Expand table, Outline, a license, a source): the link color, underlined,
 * a finger high to touch. Touched, the words themselves light up. One look for all of them. [inLine], among
 * other words (a provenance value, a picture's line), it takes the room of its words only, so they line up with the
 * words beside, above and below; its touch area reaches past them. [centred], in a card that centres its words, the
 * action's own words are in the middle and the [glyph] hangs beside them.
 * It acts a moment after the touch, as every shared button does: the light is seen even where the words go with it.
 */
@Composable
internal fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: String? = null,
    glyphAfter: String? = null,
    color: Color = MaterialTheme.colorScheme.primary,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    inLine: Boolean = false,
    centred: Boolean = false,
    /** Otherwise it is faded and answers no touch. */
    enabled: Boolean = true,
) {
    val words = remember { IntArray(1) }
    val touches = remember { MutableInteractionSource() }
    val lit = litLink(color, touches.light())
    Row(
        modifier
            .then(if (inLine) Modifier.wordsRoom(words) else Modifier)
            .heightIn(min = 48.dp)
            .clickable(touches, indication = null, enabled = enabled, role = Role.Button, onClick = afterTouch(onClick))
            .then(if (inLine) Modifier.wordsHigh(words) else Modifier)
            .padding(horizontal = LINK_SIDE)
            .alpha(if (enabled) 1f else FADED),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        if (glyph != null) Glyph(glyph, null, size = 14.dp, color = lit.color)
        DisableSelection {
            Text(text, Modifier.testTag(TEXT_ACTION), textDecoration = TextDecoration.Underline, style = style.merge(lit))
        }
        if (glyphAfter != null) Glyph(glyphAfter, null, size = 14.dp, color = lit.color)
        if (centred && glyph != null) Spacer(Modifier.width(14.dp))
    }
}

/** The room at both sides of the words that answers a touch too. */
internal val LINK_SIDE = 6.dp

/** Measures how high the words are, before the touch area makes them a finger high; [words] keeps it. */
private fun Modifier.wordsHigh(words: IntArray) = layout { measurable, constraints ->
    val drawn = measurable.measure(constraints.copy(minHeight = 0))
    words[0] = drawn.height
    val high = max(drawn.height, constraints.minHeight)
    layout(drawn.width, high) { drawn.place(0, (high - drawn.height) / 2) }
}

/** Takes the room of the words only, the touch area centred on them and reaching past, the words' left edge at its own. */
private fun Modifier.wordsRoom(words: IntArray) = layout { measurable, constraints ->
    val side = LINK_SIDE.roundToPx()
    val touch = measurable.measure(constraints.offset(horizontal = 2 * side))
    val high = words[0].coerceIn(0, touch.height)
    layout((touch.width - 2 * side).coerceAtLeast(0), high) { touch.place(-side, (high - touch.height) / 2) }
}
