package app.redacted.reader.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.redacted.reader.R
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.designsystem.fadeWhereMore
import app.redacted.reader.designsystem.family
import app.redacted.reader.model.ReaderAlignment
import app.redacted.reader.model.ReaderFont
import app.redacted.reader.model.ReaderSettings

/** The letters of the page, their size, and the side they stand at. */
@Composable
internal fun TextTab(settings: ReaderSettings, aside: Aside, onTry: SettingsChange, onChange: SettingsChange) = with(aside) {
    val panel = MaterialTheme.colorScheme.surfaceContainerHigh
    GroupName(stringResource(R.string.font), Modifier.away())
    Fonts(settings.font, Modifier.away()) { font -> onChange { it.copy(font = font) } }
    val size = stringResource(R.string.text_size)
    PillSlider(
        size,
        settings.textSize,
        ReaderSettings.TEXT_SIZES,
        { value -> slide(size, onTry) { it.copy(textSize = value) } },
        { letGo(onChange) },
        Modifier.padding(horizontal = SheetSide).stays(size, panel),
    )
    GroupName(stringResource(R.string.alignment), Modifier.away())
    Alignments(settings.alignment, Modifier.away()) { side -> onChange { it.copy(alignment = side) } }
    Reset(settings, onChange, Modifier.away()) { it.withoutText() }
}

/** Every font in its own letters, in a row that slides sideways and fades where there is more. */
@Composable
private fun Fonts(chosen: ReaderFont, modifier: Modifier, onFont: (ReaderFont) -> Unit) {
    val scroll = rememberScrollState()
    Row(
        modifier.fillMaxWidth().fadeWhereMore(scroll).horizontalScroll(scroll).padding(horizontal = SheetSide).selectableGroup(),
        Arrangement.spacedBy(8.dp),
    ) {
        ReaderFont.entries.forEach { font ->
            Choice(font == chosen, { onFont(font) }) { ink ->
                Text(
                    stringResource(font.label),
                    Modifier.padding(horizontal = 14.dp),
                    color = ink,
                    fontFamily = font.family,
                    fontSize = TextSize.NAME,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun Alignments(chosen: ReaderAlignment, modifier: Modifier, onAlign: (ReaderAlignment) -> Unit) = Row(
    modifier.fillMaxWidth().padding(horizontal = SheetSide).selectableGroup(),
    Arrangement.spacedBy(8.dp),
) {
    ReaderAlignment.entries.forEach { side ->
        val name = stringResource(side.label)
        Choice(side == chosen, { onAlign(side) }, Modifier.weight(1f).semantics { contentDescription = name }) { ink ->
            Box(Modifier.size(20.dp).drawBehind { lines(side, ink) })
        }
    }
}

/** One of several: filled when it is the chosen one. */
@Composable
private fun Choice(on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable (ink: Color) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.heightIn(min = 48.dp).clip(Rounding.Piece).background(if (on) colors.primary else Color.Transparent)
            .border(1.dp, if (on) colors.primary else colors.outline, Rounding.Piece)
            .selectable(on, role = Role.RadioButton, onClick = onClick),
        Alignment.Center,
    ) {
        content(if (on) colors.onPrimary else colors.onSurface)
    }
}

/** Four lines of text as they stand on a page with this [side]. */
private fun DrawScope.lines(side: ReaderAlignment, ink: Color) = listOf(1f, 0.6f, 1f, 0.5f).forEachIndexed { row, part ->
    val wide = size.width * if (side == ReaderAlignment.JUSTIFIED) 1f else part
    val from = when (side) {
        ReaderAlignment.LEFT, ReaderAlignment.JUSTIFIED -> 0f
        ReaderAlignment.CENTER -> (size.width - wide) / 2
        ReaderAlignment.RIGHT -> size.width - wide
    }
    val thick = 2.dp.toPx()
    drawRect(ink, Offset(from, thick + row * (size.height - 3 * thick) / 3), Size(wide, thick))
}

@get:StringRes
private val ReaderFont.label: Int
    get() = when (this) {
        ReaderFont.LITERATA -> R.string.font_literata
        ReaderFont.INTER -> R.string.font_inter
        ReaderFont.ATKINSON -> R.string.font_atkinson
        ReaderFont.JETBRAINS_MONO -> R.string.font_jetbrains_mono
        ReaderFont.OPEN_DYSLEXIC -> R.string.font_open_dyslexic
    }

@get:StringRes
private val ReaderAlignment.label: Int
    get() = when (this) {
        ReaderAlignment.LEFT -> R.string.align_left
        ReaderAlignment.CENTER -> R.string.align_center
        ReaderAlignment.RIGHT -> R.string.align_right
        ReaderAlignment.JUSTIFIED -> R.string.align_justified
    }
