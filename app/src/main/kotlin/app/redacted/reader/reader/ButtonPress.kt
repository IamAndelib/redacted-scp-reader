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

/** How much of its ink covers a button while it is touched. Material's own tenth hardly shows on amber. */
private const val PRESSED = 0.22f

/**
 * A button on a ground of its own: touched, the whole of it takes on some of its [ink], and it acts a moment after. The
 * ripple has the ink too: by itself it takes the color of the page's words, which can be that of the button's ground.
 */
@Composable
internal fun Modifier.buttonPress(ink: Color, onClick: () -> Unit): Modifier {
    val touches = remember { MutableInteractionSource() }
    val light = touches.light()
    return drawBehind { drawRect(ink, alpha = PRESSED * light) }
        .clickable(touches, ripple(color = ink), role = Role.Button, onClick = afterTouch(onClick))
}
