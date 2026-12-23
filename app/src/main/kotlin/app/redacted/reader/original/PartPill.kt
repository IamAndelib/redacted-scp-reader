package app.redacted.reader.original

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.TextSize

/**
 * FRAGMENT or SOURCE, and which of the file's withheld parts (‹ 1/3 ›), in one thin pill: the chosen word sits in a
 * filled pill of its own, so the pill reads as something to press; each arrow is a finger wide.
 */
@Composable
internal fun PartPill(
    alone: Boolean,
    onAlone: (Boolean) -> Unit,
    part: Int,
    count: Int,
    onPart: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.testTag(
            "parts",
        ).clip(CircleShape).background(colors.surfaceContainer).border(1.dp, colors.outlineVariant, CircleShape).padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.selectableGroup()) {
            listOf(true to R.string.fragment, false to R.string.source).forEach { (choice, words) ->
                val chosen = alone == choice
                Box(
                    Modifier.heightIn(
                        min = 48.dp,
                    ).clip(CircleShape).background(if (chosen) colors.surfaceContainerHighest else Color.Transparent)
                        .selectable(chosen, role = Role.RadioButton) { onAlone(choice) }.padding(horizontal = 14.dp),
                    Alignment.Center,
                ) {
                    Text(
                        stringResource(words),
                        color = if (chosen) colors.onSurface else colors.onSurfaceVariant,
                        fontFamily = FactFont,
                        fontSize = TextSize.FINE,
                        letterSpacing = 1.sp,
                        fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
        if (count > 1) {
            Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(20.dp).background(colors.outlineVariant))
            IconButton({
                onPart(part - 1)
            }, Modifier.size(48.dp), enabled = part > 0) { Glyph(Glyphs.BACK, stringResource(R.string.previous_part), size = 16.dp) }
            Text("${part + 1}/$count", fontFamily = FactFont, fontSize = TextSize.FINE, color = colors.onSurfaceVariant)
            IconButton({
                onPart(part + 1)
            }, Modifier.size(48.dp), enabled = part < count - 1) { Glyph(Glyphs.NEXT, stringResource(R.string.next_part), size = 16.dp) }
        }
    }
}

/** Where the pill sits: at the bottom, above the phone's own bar; it slides away while not [shown]. */
@Composable
internal fun BoxScope.PartPillAtBottom(shown: Boolean, pill: @Composable () -> Unit) = AnimatedVisibility(
    shown,
    Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp),
    enter = fadeIn() + slideInVertically { it },
    exit = fadeOut() + slideOutVertically { it },
) { pill() }
