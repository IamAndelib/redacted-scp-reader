package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.model.Block
import app.redacted.reader.model.withheldAt

private val Corner = RoundedCornerShape(8.dp)

/** For parts of the page that the app can't draw: withheld, in the archive's voice, with the way to the original. */
@Composable
internal fun NotYet(block: Block.Unsupported, actions: BlockActions, modifier: Modifier) {
    // A run of them is one card, drawn by its first; the others are skipped where blocks are laid out (see [hidden]).
    val count = LocalSiblings.current.takeIf { LocalPath.current.isNotEmpty() }?.withheldAt(LocalPath.current.last()) ?: 1
    if (count > 0) Withheld(count, { actions.onOpenOriginal(block.hint) }, modifier)
}

/** The blocks beside the one being drawn, for those that look at their neighbors. */
internal val LocalSiblings = compositionLocalOf { emptyList<Block>() }

/** Whether the block at [index] shows nothing: a run of withheld parts before it is drawn as one card, or the author's frame is empty. */
internal fun List<Block>.hidden(index: Int) = withheldAt(index) == 0 || (this[index] as? Block.Framed)?.blocks?.isEmpty() == true

@Composable
internal fun Withheld(count: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth()
            .background(cardGround(), Corner)
            .dashedBorder(colors.outline, Corner)
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
        Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.semantics(mergeDescendants = true) { heading() }, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Glyph(Glyphs.LOCK, null, size = 14.dp, color = colors.onSurfaceVariant)
            Text(
                if (count == 1) stringResource(R.string.withheld) else pluralStringResource(R.plurals.withheld_many, count, count),
                color = colors.onSurfaceVariant,
                fontFamily = FactFont,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
            )
        }
        Text(stringResource(R.string.withheld_why), style = MaterialTheme.typography.bodyMedium)
        TextAction(
            stringResource(if (count == 1) R.string.access_original else R.string.access_originals),
            onOpen,
            Modifier.offset(x = (-6).dp),
            glyph = Glyphs.FILE,
        )
    }
}

/** A dashed line around, as on a form where something was cut out. */
private fun Modifier.dashedBorder(color: Color, shape: RoundedCornerShape) = drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    drawOutline(
        outline,
        color,
        style = androidx.compose.ui.graphics.drawscope.Stroke(
            1.dp.toPx(),
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
        ),
    )
}
