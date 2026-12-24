package app.redacted.reader.reader

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.redacted.reader.R
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.designsystem.Scrim
import app.redacted.reader.designsystem.fadeWhereMore
import app.redacted.reader.liesLow
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Section

enum class SheetTab(@param:StringRes internal val label: Int) {
    OUTLINE(R.string.outline),
    LIGHT(R.string.light),
    TEXT(R.string.text_settings),
    SPACING(R.string.spacing),
}

/** Comes up from below while reading, or on a low screen from the side at full height: the sections of the file, and how the page looks. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReadingSheet(
    tab: SheetTab,
    onTab: (SheetTab?) -> Unit,
    sections: List<Section>,
    current: Section?,
    onJump: (Section) -> Unit,
    settings: ReaderSettings,
    times: SectionTimes? = null,
    onTry: SettingsChange = {},
    onChange: SettingsChange,
) = RedactedTheme {
    val colors = MaterialTheme.colorScheme
    // The page has to be seen while its look is picked.
    val scrim = if (tab == SheetTab.OUTLINE) Scrim else Color.Transparent
    val aside = remember { Aside() }
    val ground = aside.ground(colors.surfaceContainerHigh)
    val low = liesLow()
    val save by rememberUpdatedState(onChange)
    // A held slider that goes away, as when the phone is turned, is never told that the finger let go.
    DisposableEffect(tab, low) { onDispose { if (aside.held != null) aside.letGo(save) } }
    // Beside a held slider only the page is seen, which has its own.
    val night = if (aside.held == null) LocalNightLayer.current else NightLayer.None
    val content: @Composable ColumnScope.() -> Unit = {
        SheetContent(tab, onTab, sections, current, onJump, settings, times, onTry, aside, onChange)
    }
    if (!hasSettled(low)) {
        // Back still closes the panel, which is on its way.
        BackHandler { onTab(null) }
    } else if (low) {
        SidePanel({ onTab(null) }, scrim, ground, night, content)
    } else {
        LowSheet({ onTab(null) }, ground = ground, scrim = scrim, night = night, content = content)
    }
}

@Composable
internal fun ColumnScope.SheetContent(
    tab: SheetTab,
    onTab: (SheetTab) -> Unit,
    sections: List<Section>,
    current: Section?,
    onJump: (Section) -> Unit,
    settings: ReaderSettings,
    times: SectionTimes? = null,
    onTry: SettingsChange = {},
    aside: Aside = remember { Aside() },
    /** Last, as every change goes here. */
    onChange: SettingsChange,
) {
    val colors = MaterialTheme.colorScheme
    val strip = rememberScrollState()
    // The tabs name what is open, so no title stands under them.
    FileTabs(
        SheetTab.entries.map { stringResource(it.label) },
        tab.ordinal,
        { onTab(SheetTab.entries[it]) },
        colors.surfaceContainerHigh,
        with(aside) { Modifier.away() }.fillMaxWidth().background(colors.surfaceContainer).padding(start = 12.dp, top = 8.dp)
            .fadeWhereMore(strip).horizontalScroll(strip),
    )
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(top = 16.dp, bottom = 24.dp),
        Arrangement.spacedBy(12.dp),
    ) {
        when (tab) {
            SheetTab.OUTLINE -> Column(Modifier.padding(horizontal = SheetSide)) { Outline(sections, current, times, onJump) }
            SheetTab.LIGHT -> LightTab(settings, aside, onTry, onChange)
            SheetTab.TEXT -> TextTab(settings, aside, onTry, onChange)
            SheetTab.SPACING -> SpacingTab(settings, onChange)
        }
    }
}

/** A change of the reader's settings, whatever the others are by then. */
internal typealias SettingsChange = ((ReaderSettings) -> ReaderSettings) -> Unit

/** The room at each side of what a tab holds. */
internal val SheetSide = 24.dp

/** The name of a group of choices. */
@Composable
internal fun GroupName(name: String, modifier: Modifier = Modifier) = Text(
    name.uppercase(),
    // Heard as written, not letter by letter.
    modifier.padding(horizontal = SheetSide).semantics {
        heading()
        text = AnnotatedString(name)
    },
    style = SectionText.copy(MaterialTheme.colorScheme.onSurfaceVariant),
)

/** Takes a tab back to how it was at first; faded while it is that already. */
@Composable
internal fun Reset(
    now: ReaderSettings,
    onChange: SettingsChange,
    modifier: Modifier = Modifier,
    reset: (ReaderSettings) -> ReaderSettings,
) = TextAction(
    stringResource(R.string.reset),
    { onChange(reset) },
    modifier.padding(horizontal = SheetSide),
    inLine = true,
    enabled = reset(now) != now,
)
