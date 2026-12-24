package app.redacted.reader.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.redacted.reader.model.ReaderSettings

/** Steps a panel aside while one of its sliders is held, so the page shows what it does. Everything keeps its place. */
@Stable
internal class Aside {
    /** The name of the slider that is held. */
    var held by mutableStateOf<String?>(null)

    /** The ground of the panel, away while a slider is held. */
    fun ground(color: Color) = if (held == null) color else Color.Transparent

    /** The slider [name] is at a new value, which the page shows before it is saved. */
    fun slide(name: String, onTry: SettingsChange, change: (ReaderSettings) -> ReaderSettings) {
        held = name
        onTry(change)
    }

    /** The finger is gone: what was tried is kept. */
    fun letGo(onChange: SettingsChange) {
        held = null
        onChange { it }
    }

    /** Something of the panel that isn't the slider [named]. */
    fun Modifier.away(named: String? = null) = if (held == null || held == named) this else alpha(0f)

    /** The slider [name] itself: held, it brings its own piece of the [panel] along. */
    fun Modifier.stays(name: String, panel: Color) = away(name).then(
        if (held != name) {
            Modifier
        } else {
            Modifier.drawBehind {
                val more = 12.dp.toPx()
                val whole = Size(size.width + 2 * more, size.height + 2 * more)
                drawRoundRect(panel, Offset(-more, -more), whole, CornerRadius(more))
            }
        },
    )
}

/** The slider for one of the settings, by the name of its [label]: the panel steps [aside] while it is held. */
@Composable
internal fun SettingSlider(
    @StringRes label: Int,
    value: Int,
    range: IntRange,
    aside: Aside,
    onTry: SettingsChange,
    onChange: SettingsChange,
    change: ReaderSettings.(Int) -> ReaderSettings,
) = with(aside) {
    val name = stringResource(label)
    PillSlider(
        name,
        value,
        range,
        { new -> slide(name, onTry) { it.change(new) } },
        { letGo(onChange) },
        Modifier.padding(horizontal = SheetSide).stays(name, MaterialTheme.colorScheme.surfaceContainerHigh),
    )
}
