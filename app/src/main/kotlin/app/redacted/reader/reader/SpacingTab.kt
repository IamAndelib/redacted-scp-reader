package app.redacted.reader.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.redacted.reader.R
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Steps

/** The room between lines, letters and paragraphs, and at the sides of the page. */
@Composable
internal fun SpacingTab(settings: ReaderSettings, onChange: SettingsChange) {
    Column(Modifier.padding(horizontal = SheetSide), Arrangement.spacedBy(6.dp)) {
        Spacing(R.string.line_spacing, settings.lineSpacing, ReaderSettings.LINE_SPACINGS, { "${it / 10}.${it % 10}" }) { value ->
            onChange { it.copy(lineSpacing = value) }
        }
        Spacing(R.string.letter_spacing, settings.letterSpacing, ReaderSettings.LETTER_SPACINGS, ::short) { value ->
            onChange { it.copy(letterSpacing = value) }
        }
        Spacing(R.string.margins, settings.margins, ReaderSettings.MARGINS) { value -> onChange { it.copy(margins = value) } }
        Spacing(R.string.paragraph_gap, settings.paragraphGap, ReaderSettings.PARAGRAPH_GAPS) { value ->
            onChange { it.copy(paragraphGap = value) }
        }
    }
    Reset(settings, onChange) { it.withDefaultSpacing() }
}

/** Tenths, without the ones that say nothing: 0, 0.5, 1. */
private fun short(tenths: Int) = if (tenths % 10 == 0) "${tenths / 10}" else "${tenths / 10}.${tenths % 10}"

@Composable
private fun Spacing(@StringRes name: Int, value: Int, steps: Steps, shown: (Int) -> String = { "$it" }, onValue: (Int) -> Unit) = Stepper(
    stringResource(name),
    shown(value),
    canLess = value > steps.range.first,
    canMore = value < steps.range.last,
    onLess = { onValue(steps.less(value)) },
    onMore = { onValue(steps.more(value)) },
)
