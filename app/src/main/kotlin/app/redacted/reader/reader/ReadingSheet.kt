package app.redacted.reader.reader

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.BookFont
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.designsystem.page
import app.redacted.reader.designsystem.text
import app.redacted.reader.model.ReaderTheme
import app.redacted.reader.model.Section

enum class SheetTab(@param:StringRes internal val label: Int, @param:DrawableRes internal val icon: Int) {
    OUTLINE(R.string.outline, R.drawable.ic_list),
    LIGHT(R.string.light, R.drawable.ic_half),
}

/** Comes up from below while reading: the sections of the file, and the color of the page. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReadingSheet(
    tab: SheetTab,
    onTab: (SheetTab?) -> Unit,
    sections: List<Section>,
    current: Section?,
    onJump: (Section) -> Unit,
    theme: ReaderTheme?,
    onTheme: (ReaderTheme?) -> Unit,
) = RedactedTheme {
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        { onTab(null) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = colors.surfaceContainerHigh,
        // The colors of the page have to be seen while picking one.
        scrimColor = if (tab == SheetTab.LIGHT) Color.Transparent else Color.Black.copy(alpha = 0.32f),
        dragHandle = null,
    ) {
        SheetContent(tab, onTab, sections, current, onJump, theme, onTheme)
    }
}

@Composable
internal fun ColumnScope.SheetContent(
    tab: SheetTab,
    onTab: (SheetTab) -> Unit,
    sections: List<Section>,
    current: Section?,
    onJump: (Section) -> Unit,
    theme: ReaderTheme?,
    onTheme: (ReaderTheme?) -> Unit,
) {
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp)) {
        Text(
            stringResource(tab.label),
            Modifier.padding(bottom = 12.dp).semantics { heading() },
            fontSize = 19.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Bold,
        )
        when (tab) {
            SheetTab.OUTLINE -> Outline(sections, current, onJump)
            SheetTab.LIGHT -> Light(theme, onTheme)
        }
    }
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.outlineVariant).selectableGroup().padding(horizontal = 16.dp, vertical = 10.dp),
        Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) { SheetTab.entries.forEach { TabButton(it, it == tab, Modifier.weight(1f)) { onTab(it) } } }
}

@Composable
private fun TabButton(tab: SheetTab, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ink = if (on) colors.onPrimary else colors.onSurface
    Column(
        modifier.clip(RoundedCornerShape(8.dp)).background(if (on) colors.primary else Color.Transparent)
            .selectable(on, role = Role.Tab, onClick = onClick).heightIn(min = 60.dp).padding(4.dp),
        Arrangement.spacedBy(5.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(tab.icon), null, Modifier.size(22.dp), ink)
        Text(stringResource(tab.label), color = ink, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold)
    }
}

@Composable
private fun ColumnScope.Outline(sections: List<Section>, current: Section?, onJump: (Section) -> Unit) {
    val colors = MaterialTheme.colorScheme
    if (sections.isEmpty()) Text(stringResource(R.string.no_sections), Modifier.padding(vertical = 12.dp), color = colors.onSurfaceVariant)
    val here = sections.indexOf(current)
    sections.forEachIndexed { index, section ->
        val read = stringResource(R.string.section_read)
        Row(
            Modifier.fillMaxWidth().clickable { onJump(section) }.semantics { if (index < here) stateDescription = read }.heightIn(min = 50.dp),
            Arrangement.spacedBy(14.dp),
            Alignment.CenterVertically,
        ) {
            Box(Modifier.size(18.dp), Alignment.Center) {
                when {
                    index < here -> Icon(painterResource(R.drawable.ic_check), null, tint = colors.onSurfaceVariant)
                    index == here -> Box(Modifier.size(10.dp).background(colors.primary, CircleShape))
                    else -> Box(Modifier.size(10.dp).border(2.dp, colors.outline, CircleShape))
                }
            }
            Text(
                section.title,
                Modifier.weight(1f).spokenAs(section.title).padding(vertical = 8.dp),
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = if (index == here) FontWeight.Bold else FontWeight.Normal,
            )
            if (index == here) {
                Text(stringResource(R.string.you_are_here), color = colors.onSurfaceVariant, fontFamily = FactFont, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
    }
}

@Composable
private fun Light(theme: ReaderTheme?, onTheme: (ReaderTheme?) -> Unit) = Column(Modifier.selectableGroup(), Arrangement.spacedBy(12.dp)) {
    val colors = MaterialTheme.colorScheme
    // Larger than this it would not fit into a swatch.
    val letters = with(LocalDensity.current) { minOf(17.sp.toPx(), 24.dp.toPx()).toSp() }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        ReaderTheme.entries.forEach {
            val name = stringResource(it.label)
            val shape = RoundedCornerShape(8.dp)
            Box(
                Modifier.weight(1f).clip(shape).background(it.page)
                    .border(if (it == theme) 3.dp else 1.dp, if (it == theme) colors.primary else colors.outline, shape)
                    .selectable(it == theme, role = Role.RadioButton) { onTheme(it) }
                    .semantics { contentDescription = name }
                    .heightIn(min = 52.dp),
                Alignment.Center,
            ) {
                Text(stringResource(R.string.letters), Modifier.clearAndSetSemantics {}, color = it.text, fontFamily = BookFont, fontSize = letters, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
    Row(
        Modifier.fillMaxWidth().selectable(theme == null, role = Role.RadioButton) { onTheme(null) }.heightIn(min = 52.dp),
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        RadioButton(theme == null, onClick = null)
        Text(stringResource(R.string.same_as_app), fontSize = 16.sp, lineHeight = 22.sp)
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
