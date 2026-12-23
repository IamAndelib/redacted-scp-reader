package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.HazardBlack
import app.redacted.reader.designsystem.HazardYellow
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
    val turn = { folds.turn(path) }
    FoldShell(FoldKind.ACCESS, open, onTurn = null, modifier, {
        when {
            open -> LoggedIn(title, stringResource(R.string.access_granted), turn, fold.answer?.let(::foldTitle), form)
            form != null -> LoginForm(title, form, button, turn)
            else -> LoginLine(title, holds(fold.blocks, warns = false), button, turn)
        }
    }) { BlockColumn(fold.blocks, actions) }
}

@Composable
private fun LoginForm(title: String, form: Login, button: String, onLogIn: () -> Unit) = Column(LoginInset, Arrangement.spacedBy(12.dp)) {
    LoginTitle(title)
    form.fields.forEach { field ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            QuietLogin(field.name.uppercase())
            LoginField {
                val value = field.value.ifEmpty { BLANK }
                Text(value, Modifier.spokenAs(value), color = warningInk(), fontFamily = FactFont, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }
    }
    LogIn(button, onLogIn, Modifier.fillMaxWidth())
}

@Composable
private fun LoginLine(title: String, holds: String, button: String, onLogIn: () -> Unit) =
    Row(LoginInset, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            LoginTitle(title)
            if (holds.isNotEmpty()) QuietLogin(holds)
        }
        LogIn(button, onLogIn)
    }

/** The box that something typed stands in. */
@Composable
internal fun LoginField(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background.copy(alpha = 0.5f), shape)
            .border(1.dp, warningInk().copy(alpha = 0.4f), shape).heightIn(min = 40.dp).then(modifier)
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

/** The one filled button of a card that asks who the reader is. */
@Composable
internal fun LogIn(word: String, onClick: () -> Unit, modifier: Modifier = Modifier) = Box(
    modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(6.dp)).background(HazardYellow)
        .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
    Alignment.Center,
) {
    Text(word, color = HazardBlack, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
internal fun LoginTitle(text: String) = Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Glyph(Glyphs.LOCK, null, Modifier.padding(top = 2.dp), size = 15.dp, color = warningInk())
    Text(
        text.uppercase(),
        Modifier.spokenAs(text),
        color = warningInk(),
        fontFamily = FactFont,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
    )
}

@Composable
internal fun QuietLogin(text: String, modifier: Modifier = Modifier) = Text(
    text,
    modifier.spokenAs(text),
    // Mixed beforehand: see-through bars would show where they meet, and so would spaced ones.
    color = warningInk().copy(alpha = 0.75f).compositeOver(foldGround(FoldKind.ACCESS)),
    fontFamily = FactFont,
    fontSize = 11.sp,
    lineHeight = 15.sp,
    letterSpacing = if (hasBars(text)) 0.sp else 0.4.sp,
)

internal val LoginInset = Modifier.fillMaxWidth().padding(
    start = FoldKind.ACCESS.start,
    end = FoldKind.ACCESS.end,
    top = 12.dp,
    bottom = 14.dp,
)
