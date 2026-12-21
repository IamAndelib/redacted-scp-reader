package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.fadeWhereMore
import app.redacted.reader.designsystem.tabBehind
import app.redacted.reader.designsystem.tabPanel
import app.redacted.reader.designsystem.tabStrip
import app.redacted.reader.model.Block
import kotlin.math.abs

private val Corner = RoundedCornerShape(6.dp)

/** Code as it was typed, its lines kept; a line longer than the page wraps, so all of it is in view. */
@Composable
internal fun CodeView(code: Block.Code, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow, Corner)) {
        Text(
            code.text,
            Modifier.padding(12.dp).spokenAs(code.text),
            fontFamily = FactFont,
            fontSize = 13.sp,
            lineHeight = 20.sp,
        )
    }
}

/** The strip and the panel under it are one card: the strip rounds its top, the panel its bottom. */
private val StripShape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)
private val PanelShape = RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp)

/**
 * A row of tabs as in the agreed drawing, and what the chosen one holds. Lists the page set side by side are tabs too,
 * one list at a time across the whole width, and a swipe moves between them.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TabsView(tabs: Block.Tabs, actions: BlockActions, modifier: Modifier = Modifier) {
    // Kept with the folds, so a jump can choose a tab and a closed fold forgets nothing.
    val folds = currentFolds()
    val path = LocalPath.current
    val chosen = folds.tab(path).coerceIn(0, (tabs.tabs.size - 1).coerceAtLeast(0))
    // One step up from whatever they sit on, page or fold, on a strip one step back: as in the reading sheet.
    val ground = ground()
    val panel = tabPanel(ground)
    val under = tabStrip(ground)
    Column(modifier.fillMaxWidth()) {
        val strip = rememberScrollState()
        FileTabs(
            tabs.tabs.map { it.title },
            chosen,
            { folds.choose(path, it) },
            panel,
            Modifier.fillMaxWidth().background(under, StripShape).padding(start = 6.dp).fadeWhereMore(strip).horizontalScroll(strip),
            behind = tabBehind(panel, under),
        )
        // Each tab has places of its own, so a fold opened in one doesn't open the one at the same place in another.
        tabs.tabs.getOrNull(chosen)?.let { tab ->
            val swipe = if (tabs.columns) Modifier.swipeBetween(chosen, tabs.tabs.size) { folds.choose(path, it) } else Modifier
            Column(Modifier.fillMaxWidth().then(swipe).background(panel, PanelShape).padding(14.dp), Arrangement.spacedBy(12.dp)) {
                // What the tab holds sits on its panel: tabs inside it step up from there.
                CompositionLocalProvider(LocalPath provides path + chosen, LocalGround provides panel) {
                    if (tabs.columns) ColumnTab(tab.blocks, actions) else TabContent(tab.blocks, actions)
                }
            }
        }
    }
}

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
