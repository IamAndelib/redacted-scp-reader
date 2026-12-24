package app.redacted.reader.reader

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.designsystem.accentOn
import app.redacted.reader.designsystem.tabBehind
import kotlin.math.roundToInt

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
    /** For tabs of the file itself: the chosen one lit, with a line on top, and all of them low, as they stand in the text. */
    lit: Boolean = false,
    /** Whether the page behind a tab was never opened: it gets a dot. */
    isNew: (Int) -> Boolean = { false },
    /** Where the chosen tab lies in the row, in pixels from where the row starts: on the right in a right-to-left language. */
    onChosenAt: (IntRange) -> Unit = {},
) = Row(modifier.selectableGroup(), Arrangement.spacedBy(3.dp), Alignment.Bottom) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    labels.forEachIndexed { index, label ->
        val on = index == chosen
        val new = !on && isNew(index)
        val words = if (on && lit) accentOn(panel) else ink
        val said = if (new) stringResource(R.string.tab_unopened, label) else label
        // The whole finger-high box takes the touch; the tint shows on the tab alone.
        val press = remember { MutableInteractionSource() }
        Box(
            // Low ones reach out of their strip for a finger, as everything that takes a touch does by itself.
            Modifier.onPlaced {
                if (on) onChosenAt(it.fromStart(rtl))
            }.heightIn(min = if (lit) 0.dp else 48.dp).selectable(on, press, indication = null, role = Role.Tab) { onChoose(index) },
            Alignment.BottomStart,
        ) {
            DisableSelection {
                Text(
                    label.uppercase(),
                    Modifier.testTag(FILE_TAB)
                        // Heard as written, not letter by letter.
                        .clearAndSetSemantics { text = AnnotatedString(said) }
                        .clip(TabShape)
                        .background(if (on) panel else behind)
                        .indication(press, LocalIndication.current)
                        .then(if (on && lit) Modifier.lineOnTop(words) else Modifier)
                        .then(if (new) Modifier.dotAtEnd(accentOn(behind)) else Modifier)
                        .padding(tabPadding(lit, on)),
                    color = if (on) words else ink.copy(alpha = if (lit) 1f else 0.85f),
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

private fun Modifier.lineOnTop(color: Color) = drawBehind { drawRect(color, size = Size(size.width, 2.dp.toPx())) }

private fun tabPadding(lit: Boolean, on: Boolean) =
    PaddingValues(horizontal = if (lit) 10.dp else 14.dp, vertical = (if (lit) 4.dp else 6.dp) + (if (on) 2.dp else 0.dp))

private val Dot = 6.dp

/** A dot after the words, in the middle of their height, with the room it takes. */
private fun Modifier.dotAtEnd(color: Color) = drawBehind {
    val fromEnd = 10.dp.toPx() + Dot.toPx() / 2
    val x = if (layoutDirection == LayoutDirection.Ltr) size.width - fromEnd else fromEnd
    drawCircle(color, Dot.toPx() / 2, Offset(x, size.height / 2))
}.padding(end = Dot + 5.dp)

/** Where this lies in the row it is in, counted from the side the row starts at. */
private fun LayoutCoordinates.fromStart(rtl: Boolean): IntRange {
    val left = positionInParent().x.roundToInt()
    val start = if (rtl) (parentLayoutCoordinates?.size?.width ?: 0) - left - size.width else left
    return start..start + size.width
}
