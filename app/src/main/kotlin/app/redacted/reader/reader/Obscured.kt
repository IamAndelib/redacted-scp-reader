package app.redacted.reader.reader

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.redacted.reader.R
import app.redacted.reader.designsystem.ViewerGround
import app.redacted.reader.designsystem.ViewerInk

/** So dark a cover leaves shapes and colors of the blurred picture; a phone that can't blur gets one nothing shows through. */
private const val OVER_BLUR = 0.4f

/** A picture the page hides until a touch, when it [hides]: blurred under a dark cover, and [content] as it is after a tap anywhere on it. */
@Composable
internal fun Obscured(hides: Boolean, content: @Composable () -> Unit) {
    var revealed by rememberSaveable { mutableStateOf(false) }
    if (!hides || revealed) return content()
    Box(Modifier.fillMaxWidth().heightIn(min = 120.dp).clipToBounds(), Alignment.Center) {
        // Nothing of it is said or can be opened before it is revealed.
        Box(Modifier.focusProperties { canFocus = false }.clearAndSetSemantics {}.blur(24.dp)) { content() }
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
