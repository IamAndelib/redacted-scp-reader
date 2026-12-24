package app.redacted.reader.reader

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.designsystem.tabBehind

/** Marks each tab, so a test can find them all. */
internal const val FILE_TAB = "file-tab"

private val TabShape = Rounding.CardTop

/**
 * Typewriter tabs on top of the panel they show (code tabs, the clipping switch, the sheet, columns of lists). The chosen
 * one is of the panel's own [panel] color and joins it; the others are sheets of [behind] with dimmed words, a little
 * lower, lying behind. The panel below is drawn by the caller, square at the corner under the tabs.
 */
@Composable
internal fun FileTabs(
    labels: List<String>,
    chosen: Int,
    onChoose: (Int) -> Unit,
    panel: Color,
    modifier: Modifier = Modifier,
    ink: Color = MaterialTheme.colorScheme.onSurface,
    behind: Color = tabBehind(panel),
) = Row(modifier.selectableGroup(), Arrangement.spacedBy(3.dp), Alignment.Bottom) {
    labels.forEachIndexed { index, label ->
        val on = index == chosen
        // The whole finger-high box takes the touch; the tint shows on the tab alone.
        val press = remember { MutableInteractionSource() }
        Box(
            Modifier.heightIn(min = 48.dp).selectable(on, press, indication = null, role = Role.Tab) { onChoose(index) },
            Alignment.BottomStart,
        ) {
            DisableSelection {
                Text(
                    label.uppercase(),
                    Modifier.testTag(FILE_TAB)
                        // Heard as written, not letter by letter.
                        .clearAndSetSemantics { text = AnnotatedString(label) }
                        .clip(TabShape)
                        .background(if (on) panel else behind)
                        .indication(press, LocalIndication.current)
                        .padding(horizontal = 14.dp, vertical = if (on) 8.dp else 6.dp),
                    color = if (on) ink else ink.copy(alpha = 0.85f),
                    fontFamily = FactFont,
                    fontSize = TextSize.FINE,
                    letterSpacing = 0.7.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}
