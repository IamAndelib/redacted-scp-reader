package app.redacted.reader.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import app.redacted.reader.afterTouch
import app.redacted.reader.designsystem.highlightOn

/** How much of a touched button is covered. Together with the ripple's tenth it is a soft highlight that shows on amber too. */
private const val PRESSED = 0.2f

/**
 * A button on a [ground] of its own: touched, the whole of it is highlighted, and it acts a moment after. The ripple has the
 * same color: by itself it takes that of the page's words, which can be that of the button's ground.
 */
@Composable
internal fun Modifier.buttonPress(ground: Color, ink: Color, onClick: () -> Unit): Modifier {
    val touches = remember { MutableInteractionSource() }
    val light = touches.light()
    val highlight = highlightOn(ground, ink)
    return drawBehind { drawRect(highlight, alpha = PRESSED * light) }
        .clickable(touches, ripple(color = highlight), role = Role.Button, onClick = afterTouch(onClick))
}
