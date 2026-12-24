package app.redacted.reader.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.BookFont
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.designsystem.page
import app.redacted.reader.designsystem.text
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.ReaderTheme

/** The colors of the page, how bright it is and how warm. */
@Composable
internal fun LightTab(settings: ReaderSettings, aside: Aside, onTry: SettingsChange, onChange: SettingsChange) = with(aside) {
    val panel = MaterialTheme.colorScheme.surfaceContainerHigh
    val inside = Modifier.padding(horizontal = SheetSide)
    GroupName(stringResource(R.string.page_color), Modifier.away())
    PageColors(settings.theme, Modifier.away()) { theme -> onChange { it.copy(theme = theme) } }
    val brightness = stringResource(R.string.brightness)
    PillSlider(
        brightness,
        settings.brightness,
        ReaderSettings.BRIGHTNESS,
        { value -> slide(brightness, onTry) { it.copy(brightness = value) } },
        { letGo(onChange) },
        inside.stays(brightness, panel),
    )
    val warmth = stringResource(R.string.warmth)
    PillSlider(
        warmth,
        settings.warmth,
        ReaderSettings.WARMTH,
        { value -> slide(warmth, onTry) { it.copy(warmth = value) } },
        { letGo(onChange) },
        inside.stays(warmth, panel),
    )
    Reset(settings, onChange, Modifier.away()) { it.withoutLight() }
}

@Composable
private fun PageColors(theme: ReaderTheme?, modifier: Modifier, onTheme: (ReaderTheme?) -> Unit) = Column(
    modifier.padding(horizontal = SheetSide).selectableGroup(),
    Arrangement.spacedBy(8.dp),
) {
    val colors = MaterialTheme.colorScheme
    // Larger than this it would not fit into a swatch.
    val letters = with(LocalDensity.current) { minOf(TextSize.STORY.toPx(), 24.dp.toPx()).toSp() }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        ReaderTheme.entries.forEach {
            val name = stringResource(it.label)
            val shape = Rounding.Card
            Box(
                Modifier.weight(1f).clip(shape).background(it.page)
                    .border(if (it == theme) 3.dp else 1.dp, if (it == theme) colors.primary else colors.outline, shape)
                    .selectable(it == theme, role = Role.RadioButton) { onTheme(it) }
                    .semantics { contentDescription = name }
                    .heightIn(min = 52.dp),
                Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.letters),
                    Modifier.clearAndSetSemantics {
                    },
                    color = it.text,
                    fontFamily = BookFont,
                    fontSize = letters,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
    Row(
        Modifier.fillMaxWidth().rowChoice(theme == null, Role.RadioButton) { onTheme(null) }.heightIn(min = 52.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        RadioButton(theme == null, onClick = null)
        Text(stringResource(R.string.same_as_app), fontSize = TextSize.NAME, lineHeight = 22.sp)
    }
}

@get:StringRes
private val ReaderTheme.label: Int
    get() = when (this) {
        ReaderTheme.LIGHT -> R.string.page_light
        ReaderTheme.SEPIA -> R.string.page_sepia
        ReaderTheme.GRAY -> R.string.page_gray
        ReaderTheme.DARK -> R.string.page_dark
        ReaderTheme.BLACK -> R.string.page_black
        ReaderTheme.TERMINAL -> R.string.page_terminal
    }
