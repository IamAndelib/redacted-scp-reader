package app.redacted.reader.reader

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.redacted.reader.R
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.ViewerGround
import app.redacted.reader.designsystem.ViewerInk

/** So dark a cover leaves shapes and colors of the blurred picture; a phone that can't blur gets one nothing shows through. */
private const val OVER_BLUR = 0.4f

/**
 * A picture the page hides until a touch, when it [hides]: blurred under a dark cover, and as it is after a tap anywhere on it.
 * [content] draws it, and once revealed gets what covers it again.
 */
@Composable
internal fun Obscured(hides: Boolean, content: @Composable (onObscure: (() -> Unit)?) -> Unit) {
    var revealed by rememberSaveable { mutableStateOf(false) }
    if (!hides) return content(null)
    if (revealed) return content { revealed = false }
    Box(Modifier.fillMaxWidth().heightIn(min = 120.dp).clipToBounds(), Alignment.Center) {
        // Nothing of it is said or can be opened before it is revealed.
        Box(Modifier.focusProperties { canFocus = false }.clearAndSetSemantics {}.blur(24.dp)) { content(null) }
        val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        Column(
            Modifier.matchParentSize().background(if (canBlur) ViewerGround.copy(alpha = OVER_BLUR) else ViewerGround)
                .clickable(role = Role.Button) { revealed = true },
            Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            Alignment.CenterHorizontally,
        ) {
            Stamp(stringResource(R.string.obscured), ViewerInk, small = true)
            Text(
                stringResource(R.string.reveal),
                color = ViewerInk,
                textDecoration = TextDecoration.Underline,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private val MARK = 22.dp

/** How far a mark on a picture stands from the picture's edges. */
internal val MARK_IN = 10.dp

private val TOUCH = 48.dp

/** How much of the touch area round a mark reaches past the picture. */
private val PAST = (TOUCH - MARK) / 2 - MARK_IN

/** Covers the picture again: a crossed eye at its top right, above the mark that says it opens larger. */
@Composable
internal fun ObscureMark(onObscure: () -> Unit, modifier: Modifier) = IconButton(onObscure, modifier.offset(PAST, -PAST).size(TOUCH)) {
    PictureMark(Glyphs.HIDE, stringResource(R.string.obscure))
}

/** A small mark on a picture, clear on light ones and dark ones. */
@Composable
internal fun PictureMark(glyph: String, label: String?, modifier: Modifier = Modifier) =
    Glyph(glyph, label, modifier, size = MARK, color = ViewerInk, shadow = Shadow(ViewerGround, blurRadius = 6f))
