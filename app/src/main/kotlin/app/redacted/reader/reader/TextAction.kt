package app.redacted.reader.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.redacted.reader.designsystem.Glyph

/** Marks every text action, so a test can find them all. */
internal const val TEXT_ACTION = "text-action"

/** Where a pressed text action shows its tint: a little room round the words, with soft corners. */
private val Pressed = RoundedCornerShape(6.dp)

/** How links in running text look, and the soft tint behind their words while pressed (a browser's, not a grey box). */
@Composable
internal fun linkStyles(color: Color = MaterialTheme.colorScheme.primary) = TextLinkStyles(
    style = SpanStyle(color, textDecoration = TextDecoration.Underline),
    pressedStyle = SpanStyle(color, textDecoration = TextDecoration.Underline, background = color.copy(alpha = 0.2f)),
)

/**
 * Words that do something (Access original, Expand table, Outline, a license, a source): the link color, underlined,
 * at least a finger high, and a rounded tint of the link color while pressed. One look for all of them.
 */
@Composable
internal fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glyph: String? = null,
    color: Color = MaterialTheme.colorScheme.primary,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
) = Row(
    modifier
        .heightIn(min = 48.dp)
        .clip(Pressed)
        .clickable(remember { MutableInteractionSource() }, ripple(color = color), role = Role.Button, onClick = onClick)
        .padding(horizontal = 6.dp),
    Arrangement.spacedBy(8.dp),
    Alignment.CenterVertically,
) {
    if (glyph != null) Glyph(glyph, null, size = 14.dp, color = color)
    Text(text, Modifier.testTag(TEXT_ACTION), color = color, textDecoration = TextDecoration.Underline, style = style)
}
