package app.redacted.reader.reader

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.designsystem.accentOn
import app.redacted.reader.designsystem.fadeWhereMore
import app.redacted.reader.designsystem.oneStepUp
import app.redacted.reader.designsystem.tabStrip
import app.redacted.reader.model.Block
import kotlin.math.abs

/** The strip and the panel under it are one card: the strip rounds its top, the panel its bottom. */
private val StripShape = Rounding.CardTop
private val PanelShape = Rounding.CardBottom

/**
 * A row of tabs and what the chosen one holds. Lists the page set side by side are tabs too,
 * one list at a time across the whole width, and a swipe moves between them.
 */
@Composable
internal fun TabsView(tabs: Block.Tabs, actions: BlockActions, modifier: Modifier = Modifier) {
    // Kept with the folds, so a jump can choose a tab and a closed fold forgets nothing.
    val folds = currentFolds()
    val path = LocalPath.current
    val chosen = folds.tab(path).coerceIn(0, (tabs.tabs.size - 1).coerceAtLeast(0))
    // One step up from whatever they sit on, page or fold, on a strip one step back: as in the reading sheet.
    val ground = ground()
    val panel = oneStepUp(ground)
    val under = tabStrip(ground)
    val count = tabs.tabs.size
    // Lists side by side are read one or the other; pages are read all.
    val arePages = !tabs.columns
    LaunchedEffect(path, chosen) { if (arePages) folds.see(path + chosen) }
    Column(modifier.fillMaxWidth()) {
        val strip = rememberScrollState()
        var lit by remember { mutableStateOf<IntRange?>(null) }
        KeepInView(lit, strip)
        FileTabs(
            tabs.tabs.map { it.title },
            chosen,
            { folds.choose(path, it) },
            panel,
            Modifier.fillMaxWidth().background(
                under,
                StripShape,
            ).padding(start = 4.dp, top = 4.dp).fadeWhereMore(strip).horizontalScroll(strip),
            // They lie on the strip as sheets of their own: seen at once, not only when looked for.
            behind = oneStepUp(panel),
            lit = true,
            isNew = { arePages && !folds.isSeen(path + it) },
            onChosenAt = { lit = it },
        )
        // Each tab has places of its own, so a fold opened in one doesn't open the one at the same place in another.
        tabs.tabs.getOrNull(chosen)?.let { tab ->
            val swipe = if (tabs.columns) Modifier.swipeBetween(chosen, count) { folds.choose(path, it) } else Modifier
            Column(Modifier.fillMaxWidth().then(swipe).background(panel, PanelShape)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), Arrangement.spacedBy(12.dp)) {
                    // What the tab holds sits on its panel: tabs inside it step up from there.
                    CompositionLocalProvider(LocalPath provides path + chosen, LocalGround provides panel) {
                        if (tabs.columns) ColumnTab(tab.blocks, actions) else TabContent(tab.blocks, actions)
                    }
                }
                val next = chosen + 1
                val opened = (0 until count).count { it == chosen || folds.isSeen(path + it) }
                if (arePages && next < count) {
                    NextPage(tabs.tabs[next].title, opened, count, accentOn(panel)) {
                        actions.onPage?.invoke(path, next) ?: folds.choose(path, next)
                    }
                } else if (arePages && opened < count) {
                    // The last page, but not the last to read.
                    PagesOpened(opened, count, Modifier.align(Alignment.End).padding(start = 14.dp, end = 14.dp, bottom = 12.dp))
                }
            }
        }
    }
}

/** The chosen [tab] can lie beyond the edge of its [strip] when a link or the row at the page's end chose it. */
@Composable
private fun KeepInView(tab: IntRange?, strip: ScrollState) = LaunchedEffect(tab) {
    if (tab != null && (tab.first < strip.value || tab.last > strip.value + strip.viewportSize)) strip.animateScrollTo(tab.first)
}

@Composable
private fun PagesOpened(opened: Int, all: Int, modifier: Modifier = Modifier) = DisableSelection {
    SmallLine(stringResource(R.string.pages_opened, opened, all), modifier)
}

/** At the end of a page, where the reader is when the next one is due; with how many of [all] pages were [opened]. */
@Composable
private fun NextPage(title: String, opened: Int, all: Int, ink: Color, onClick: () -> Unit) = DisableSelection {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        // The row alone: far down a tall part clipped to uneven corners, Android passes no touch on.
        Modifier.fillMaxWidth().clip(PanelShape).clickable(
            role = Role.Button,
            onClick = onClick,
        ).heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                SmallLine(stringResource(R.string.next_page))
                PagesOpened(opened, all)
            }
            Text(title, Modifier.spokenAs(title), color = ink, style = CardTitle)
        }
        Glyph(Glyphs.NEXT, null, size = 14.dp, color = ink)
    }
}

@Composable
private fun SmallLine(words: String, modifier: Modifier = Modifier) = Text(
    words,
    modifier,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontFamily = FactFont,
    fontSize = TextSize.FINE,
    lineHeight = 18.sp,
    letterSpacing = 0.6.sp,
)

/** A sideways swipe of 48 dp or more moves to the next or the previous of [count], as a reader turns pages. */
private fun Modifier.swipeBetween(chosen: Int, count: Int, onChoose: (Int) -> Unit): Modifier = composed {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val now by rememberUpdatedState(chosen)
    val choose by rememberUpdatedState(onChoose)
    pointerInput(count, rtl) {
        var moved = 0f
        detectHorizontalDragGestures(
            onDragStart = { moved = 0f },
            onHorizontalDrag = { change, drag ->
                change.consume()
                moved += drag
            },
            onDragEnd = {
                val forward = if (rtl) moved > 0 else moved < 0
                val next = now + if (forward) 1 else -1
                if (abs(moved) >= 48.dp.toPx() && next in 0 until count) choose(next)
            },
        )
    }
}
