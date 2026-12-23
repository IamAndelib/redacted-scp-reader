package app.redacted.reader.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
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
import kotlinx.coroutines.flow.collectLatest

/** After so many wrong codes the lock can be passed without one: it is a puzzle, but nobody is kept out of the story. */
private const val TRIES = 3

/** A part of the page behind a [passcode] that is hidden in the story: its reader types it, or in the end passes the lock without. */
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
    FoldShell(FoldKind.ACCESS, open, onTurn = null, modifier, {
        if (open) {
            LoggedIn(title, stringResource(if (known) R.string.access_granted else R.string.access_overridden), { folds.turn(path) })
        } else {
            Lock(title, passcode, turn)
        }
    }) { BlockColumn(fold.blocks, actions) }
}

/** [onOpen] gets whether the code was typed. Nobody can be refused for a code the app doesn't know, so then there is no field. */
@Composable
private fun Lock(title: String, passcode: Passcode, onOpen: (Boolean) -> Unit) {
    var typing by remember { mutableStateOf(false) }
    Column(Modifier.staysInView(typing).onFocusChanged { typing = it.hasFocus }.then(LoginInset), Arrangement.spacedBy(12.dp)) {
        LockParts(title, passcode, onOpen)
    }
}

/**
 * While [wanted], all of it is scrolled into view, again whenever its size or the keyboard's changes: by itself the page only
 * keeps the line that is typed in above the keyboard, and what stands under it is missed.
 */
@Composable
private fun Modifier.staysInView(wanted: Boolean): Modifier {
    val whole = remember { BringIntoViewRequester() }
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    var height by remember { mutableIntStateOf(0) }
    LaunchedEffect(wanted) {
        if (wanted) snapshotFlow { height to keyboard.getBottom(density) }.collectLatest { whole.bringIntoView() }
    }
    return bringIntoViewRequester(whole).onSizeChanged { height = it.height }
}

@Composable
private fun LockParts(title: String, passcode: Passcode, onOpen: (Boolean) -> Unit) {
    val typed = rememberTextFieldState()
    var refused by rememberSaveable { mutableIntStateOf(0) }
    val enter = {
        when {
            passcode.opens(typed.text.toString()) -> onOpen(true)
            typed.text.isNotBlank() -> refused++
        }
    }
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
    FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        if (passcode.code != null) {
            LogIn(stringResource(R.string.enter), enter)
        }
        if (passcode.code == null || refused >= TRIES) {
            TextAction(stringResource(R.string.override_lock), { onOpen(false) }, color = warningInk())
        }
    }
    if (refused > 0) {
        val denied =
            if (refused < TRIES) stringResource(R.string.access_denied_of, refused, TRIES) else stringResource(R.string.access_denied)
        QuietLogin(denied, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}
