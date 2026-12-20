package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.model.Block

private val Corner = RoundedCornerShape(6.dp)

/** Code as it was typed: no line is wrapped, long ones slide sideways. */
@Composable
internal fun CodeView(code: Block.Code, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow, Corner).horizontalScroll(rememberScrollState())) {
        Text(
            code.text,
            Modifier.padding(12.dp).spokenAs(code.text),
            fontFamily = FactFont,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            softWrap = false,
        )
    }
}

/** A row of tabs as in the agreed drawing, and what the chosen one holds. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TabsView(tabs: Block.Tabs, actions: BlockActions, modifier: Modifier = Modifier) {
    var chosen by rememberSaveable(tabs) { mutableIntStateOf(0) }
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        FlowRow(Modifier.selectableGroup(), Arrangement.spacedBy(6.dp)) {
            tabs.tabs.forEachIndexed { index, tab ->
                val selected = index == chosen
                val colors = MaterialTheme.colorScheme
                Box(
                    Modifier.heightIn(min = 48.dp).selectable(selected, role = Role.Tab) { chosen = index },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        tab.title,
                        Modifier.clip(Corner)
                            .then(if (selected) Modifier.background(colors.primary) else Modifier.border(1.dp, colors.outline, Corner))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        color = if (selected) colors.onPrimary else colors.onSurface,
                        fontFamily = FactFont,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
        // Each tab has places of its own, so a fold opened in one doesn't open the one at the same place in another.
        tabs.tabs.getOrNull(chosen)?.let { tab ->
            CompositionLocalProvider(LocalPath provides LocalPath.current + chosen) { TabContent(tab.blocks, actions) }
        }
    }
}
