package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.HazardBlack
import app.redacted.reader.designsystem.HazardYellow
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.designsystem.isLargeText
import app.redacted.reader.designsystem.warningInk
import app.redacted.reader.model.Block
import app.redacted.reader.model.Login
import app.redacted.reader.model.answer
import app.redacted.reader.model.asksLogin
import app.redacted.reader.model.foldTitle

/** In a field the page leaves empty. The app never makes up a name. */
private const val BLANK = "██████"

/**
 * A fold behind a login the page plays: with the page's form, or in one line where the page has only a label. Nobody types
 * anything, the button is all there is to it: nothing else on the card answers a touch, and once in, only "Log out" does.
 */
@Composable
internal fun LoginFold(fold: Block.Collapsible, actions: BlockActions, modifier: Modifier) {
    val folds = currentFolds()
    val path = LocalPath.current
    val open = folds.isOpen(path)
    val form = fold.login
    val word = stringResource(R.string.log_in)
    val asks = asksLogin(fold.showLabel)
    // A form's fold can have a name of its own ("Connect"): then that is what the button says.
    val button = if (form != null && !asks) foldTitle(fold.showLabel) else word
    val title = form?.title.orEmpty().ifBlank { if (asks) foldTitle(fold.showLabel) else word }
    if (fold.blocks.isEmpty()) return LoggedInAlready(title, form, modifier)
    val turn = { folds.turn(path) }
    FoldShell(FoldKind.ACCESS, open, onTurn = null, modifier, {
        when {
            open -> LoggedIn(title, stringResource(R.string.access_granted), turn, fold.answer?.let(::foldTitle), form)
            form != null -> LoginForm(title, form, button, turn)
            else -> LoginLine(title, holds(fold.blocks, warns = false), button, turn)
        }
    }) { BlockColumn(fold.blocks, actions) }
}

/** A login that is only a picture of one: nothing is behind it on the wiki either, so there is no button. */
@Composable
private fun LoggedInAlready(title: String, form: Login?, modifier: Modifier) =
    FoldShell(FoldKind.ACCESS, open = false, onTurn = null, modifier, {
        Column(LoginInset, Arrangement.spacedBy(12.dp)) {
            LoginTitle(title)
            form?.let { LoginFields(it) }
            Stamp(stringResource(R.string.access_granted), warningInk(), small = true)
        }
    }) {}

@Composable
private fun LoginForm(title: String, form: Login, button: String, onLogIn: () -> Unit) = Column(LoginInset, Arrangement.spacedBy(12.dp)) {
    LoginTitle(title)
    LoginFields(form)
    LogIn(button, onLogIn, Modifier.fillMaxWidth())
}

@Composable
private fun LoginFields(form: Login) {
    form.fields.forEach { field ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            QuietLogin(field.name.uppercase())
            LoginField {
                val value = field.value.ifEmpty { BLANK }
                Text(
                    value,
                    Modifier.spokenAs(value),
                    color = warningInk(),
                    fontFamily = FactFont,
                    fontSize = TextSize.PLAIN,
                    lineHeight = 20.sp,
                )
            }
        }
    }
}

/** Side by side, or with large text the button under the words, which would break in the middle of a word beside it. */
@Composable
private fun LoginLine(title: String, holds: String, button: String, onLogIn: () -> Unit) {
    val words = @Composable { modifier: Modifier ->
        Column(modifier, Arrangement.spacedBy(3.dp)) {
            LoginTitle(title)
            if (holds.isNotEmpty()) QuietLogin(holds)
        }
    }
    if (isLargeText()) {
        Column(LoginInset, Arrangement.spacedBy(12.dp)) {
            words(Modifier)
            LogIn(button, onLogIn, Modifier.fillMaxWidth())
        }
    } else {
        Row(LoginInset, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            words(Modifier.weight(1f))
            LogIn(button, onLogIn)
        }
    }
}

/** The box that something typed stands in. */
@Composable
private fun LoginField(content: @Composable BoxScope.() -> Unit) {
    val shape = Rounding.Piece
    Box(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background.copy(alpha = 0.5f), shape)
            .border(1.dp, warningInk().copy(alpha = 0.4f), shape).heightIn(min = 40.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        Alignment.CenterStart,
        content = content,
    )
}

/** Stamped [granted]; the page's own [answer] stands instead of the title and the stamp: it can be a refusal. */
@Composable
internal fun LoggedIn(title: String, granted: String, onLogOut: () -> Unit, answer: String? = null, form: Login? = null) =
    Column(LoginInset, Arrangement.spacedBy(6.dp)) {
        val stamped = answer == null || answer.filter(Char::isLetter).equals(granted.filter(Char::isLetter), ignoreCase = true)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) { LoginTitle(if (stamped) title else answer) }
            TextAction(stringResource(R.string.log_out), onLogOut, color = warningInk(), inLine = true)
        }
        form?.names()?.let { QuietLogin(it) }
        if (stamped) Stamp(granted, warningInk(), Modifier.padding(top = 2.dp), small = true)
    }

/** Who logged in: the fields without those that only hold dots or stars. */
private fun Login.names(): String? =
    fields.map { it.value.ifEmpty { BLANK } }.filter { it.any(Char::isLetterOrDigit) || hasBars(it) }.joinToString(" · ").ifEmpty { null }

/** The main step of a card that asks who the reader is, in the card's amber. */
@Composable
private fun LogIn(word: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    MainButton(word, onClick, modifier, ground = HazardYellow, ink = HazardBlack)

@Composable
internal fun LoginTitle(text: String) = Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Glyph(Glyphs.LOCK, null, Modifier.padding(top = 2.dp), size = 15.dp, color = warningInk())
    Text(text.uppercase(), Modifier.spokenAs(text), color = warningInk(), style = CardTitle)
}

@Composable
private fun QuietLogin(text: String) = Text(
    text,
    Modifier.spokenAs(text),
    // Mixed beforehand: see-through bars would show where they meet, and so would spaced ones.
    color = warningInk().copy(alpha = 0.75f).compositeOver(foldGround(FoldKind.ACCESS)),
    fontFamily = FactFont,
    fontSize = TextSize.FINE,
    lineHeight = 16.sp,
    letterSpacing = if (hasBars(text)) 0.sp else 0.4.sp,
)

internal val LoginInset = Modifier.fillMaxWidth().padding(
    start = FoldKind.ACCESS.start,
    end = FoldKind.ACCESS.end,
    top = 12.dp,
    bottom = 14.dp,
)
