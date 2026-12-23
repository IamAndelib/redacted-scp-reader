package app.redacted.reader.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.warningInk
import app.redacted.reader.model.Block
import app.redacted.reader.model.Passcode

/** A part of the page behind a [passcode] that is hidden in the story: its reader types it, or passes the lock without. */
@Composable
internal fun PasscodeFold(fold: Block.Collapsible, passcode: Passcode, actions: BlockActions, modifier: Modifier) {
    val folds = currentFolds()
    val path = LocalPath.current
    val open = folds.isOpen(path)
    var known by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.passcode_required)
    val turn = { byCode: Boolean ->
        known = byCode
        folds.turn(path)
    }
    FoldShell(warns = true, open, if (open) ({ folds.turn(path) }) else null, modifier, {
        if (open) {
            LoggedIn(title, stringResource(if (known) R.string.access_granted else R.string.access_overridden))
        } else {
            Lock(title, passcode, turn)
        }
    }) { BlockColumn(fold.blocks, actions) }
}

/** [onOpen] gets whether the code was typed. Nobody can be refused for a code the app doesn't know, so then there is no field. */
@Composable
private fun Lock(title: String, passcode: Passcode, onOpen: (Boolean) -> Unit) = Column(LoginInset, Arrangement.spacedBy(12.dp)) {
    val typed = rememberTextFieldState()
    var refused by rememberSaveable { mutableStateOf(false) }
    val enter = { if (passcode.opens(typed.text.toString())) onOpen(true) else refused = true }
    LoginTitle(title)
    if (passcode.code != null) {
        val hint = stringResource(R.string.passcode)
        val style = TextStyle(warningInk(), 14.sp, fontFamily = FactFont, lineHeight = 20.sp)
        BasicTextField(
            typed,
            Modifier.fillMaxWidth().semantics { contentDescription = hint },
            textStyle = style,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Go),
            onKeyboardAction = { enter() },
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(warningInk()),
            decorator = { words ->
                LoginField(Modifier.heightIn(min = 48.dp)) {
                    if (typed.text.isEmpty()) Text(hint, color = warningInk().copy(alpha = 0.75f), style = style)
                    words()
                }
            },
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
        if (passcode.code != null) {
            LogIn(stringResource(R.string.enter), Modifier.heightIn(min = 48.dp), Modifier.clickable(role = Role.Button, onClick = enter))
        }
        TextAction(stringResource(R.string.override_lock), { onOpen(false) }, color = warningInk())
    }
    if (refused) QuietLogin(stringResource(R.string.access_denied), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}
