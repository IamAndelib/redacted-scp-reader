package app.redacted.reader.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.afterTouch
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.HazardYellow
import app.redacted.reader.designsystem.RecordingRed
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TerminalBright
import app.redacted.reader.designsystem.TerminalGround
import app.redacted.reader.designsystem.TerminalWords
import app.redacted.reader.designsystem.TextSize

private val Typed = TextStyle(
    TerminalWords,
    TextSize.NAME,
    FontWeight.SemiBold,
    fontFamily = FactFont,
    lineHeight = 22.sp,
    letterSpacing = 0.6.sp,
)

/** A code typed on the terminal shows as asterisks, one for each letter, so the cursor stays where it is. */
private val Asterisks = OutputTransformation { repeat(length) { replace(it, it + 1, "*") } }

/** The glass a passcode is typed on: a [line], and under it the [foot] with what can be done. It lights up with every one [refused]. */
@Composable
internal fun Terminal(refused: Int, line: @Composable () -> Unit, foot: @Composable () -> Unit) {
    val flash = remember { Animatable(0f) }
    // Turned sideways the terminal is made anew: only a refusal it hasn't shown lights it up.
    var shown by remember { mutableIntStateOf(refused) }
    LaunchedEffect(refused) {
        if (refused > shown) {
            shown = refused
            flash.snapTo(0.35f)
            flash.animateTo(0f, tween(450))
        }
    }
    Column(
        Modifier.fillMaxWidth().clip(Rounding.Piece).background(TerminalGround).glass { flash.value }
            .border(1.5.dp, HazardYellow, Rounding.Piece),
    ) {
        line()
        HorizontalDivider(color = HazardYellow.copy(alpha = 0.35f))
        FlowRow(
            Modifier.fillMaxWidth().padding(start = 16.dp),
            Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) { foot() }
    }
}

/** Light at the edges of the glass, its lines across, and over all of it as much light as [flash] says. */
private fun Modifier.glass(flash: () -> Float) = drawWithContent {
    drawRect(
        Brush.radialGradient(
            0.5f to Color.Transparent,
            1f to HazardYellow.copy(alpha = 0.16f),
            radius = (size.width * 0.6f).coerceAtLeast(1f),
        ),
    )
    drawContent()
    val line = 1.dp.toPx()
    var y = 0f
    while (y < size.height) {
        drawRect(TerminalWords.copy(alpha = 0.07f), Offset(0f, y), Size(size.width, line))
        y += 3 * line
    }
    drawRect(HazardYellow, alpha = flash())
}

/** Where the code is typed. What the terminal [says] stands in it until then, faded: what to type, or that it was refused. */
@Composable
internal fun CodeLine(typed: TextFieldState, says: String, onEnter: () -> Unit) {
    val name = stringResource(R.string.passcode)
    BasicTextField(
        typed,
        Modifier.fillMaxWidth().semantics { contentDescription = name },
        textStyle = Typed,
        // The keyboard neither suggests nor remembers what is typed as a password.
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Go),
        onKeyboardAction = { onEnter() },
        lineLimits = TextFieldLineLimits.SingleLine,
        outputTransformation = Asterisks,
        cursorBrush = SolidColor(HazardYellow),
        decorator = { words -> Line(says.takeIf { typed.text.isEmpty() }, words) },
    )
}

/** A line nobody can type on: it only [says] something. */
@Composable
internal fun Line(says: String?, words: @Composable () -> Unit = {}) = Row(
    Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 14.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text("›", Modifier.width(22.dp).clearAndSetSemantics {}, style = Typed.copy(fontSize = TextSize.STORY))
    Box(Modifier.weight(1f)) {
        if (says != null) {
            Text(
                says,
                style = Typed.copy(TerminalWords.copy(alpha = 0.62f), fontWeight = FontWeight.Medium),
            )
        }
        words()
    }
}

/** The line once it is shut: a lock where the prompt was, and what it [says] lit up. */
@Composable
internal fun ShutLine(says: String) = Row(
    Modifier.fillMaxWidth().background(HazardYellow.copy(alpha = 0.12f)).heightIn(min = 54.dp).padding(horizontal = 14.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.width(22.dp)) { Glyph(Glyphs.LOCK, null, size = 16.dp, color = TerminalBright) }
    Text(
        says,
        Modifier.weight(1f),
        style = Typed.copy(TerminalBright, fontWeight = FontWeight.Bold, shadow = Shadow(HazardYellow, blurRadius = 18f)),
    )
}

/** One lamp for each try, red for each one [refused]. They stay while the line changes, so a screen reader hears a refusal from them. */
@Composable
internal fun Lamps(refused: Int, tries: Int) {
    val said = stringResource(R.string.refused_of, refused, tries)
    Row(
        Modifier.semantics {
            contentDescription = said
            liveRegion = LiveRegionMode.Polite
        }.padding(vertical = 12.dp),
        Arrangement.spacedBy(6.dp),
    ) {
        repeat(tries) {
            val on = it < refused
            Box(
                Modifier.size(
                    10.dp,
                ).background(if (on) RecordingRed else Color.Transparent).border(1.dp, if (on) RecordingRed else TerminalWords),
            )
        }
    }
}

/** "[ ENTER ]": a [word] on the glass that does something. */
@Composable
internal fun TerminalKey(word: String, onClick: () -> Unit) = Box(
    Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = afterTouch(onClick)).padding(horizontal = 16.dp),
    Alignment.Center,
) {
    Text(
        "[ ${word.uppercase()} ]",
        Modifier.clearAndSetSemantics { text = AnnotatedString(word) },
        style = Typed.copy(fontSize = TextSize.PLAIN, letterSpacing = 1.2.sp),
    )
}
