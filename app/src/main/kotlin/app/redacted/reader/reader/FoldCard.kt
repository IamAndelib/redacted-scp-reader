package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.HazardBlack
import app.redacted.reader.designsystem.HazardYellow
import app.redacted.reader.designsystem.warningInk
import app.redacted.reader.model.Block
import app.redacted.reader.model.asksLogin
import app.redacted.reader.model.foldContents
import app.redacted.reader.model.foldTitle
import app.redacted.reader.model.warns

/** Whether the fold being drawn is opened out as rows of the page's list (see [pageRows]): then it draws its heading alone. */
internal val LocalFlatFold = compositionLocalOf { false }

/** A part the reader opens and closes: a band at the left, its name in capitals, what it holds, and + or −. */
@Composable
internal fun Fold(fold: Block.Collapsible, actions: BlockActions, modifier: Modifier) {
    fold.passcode?.let { return PasscodeFold(fold, it, actions, modifier) }
    if (fold.asksLogin) return LoginFold(fold, actions, modifier)
    val folds = currentFolds()
    val path = LocalPath.current
    val open = folds.isOpen(path)
    val label = foldTitle((if (open) fold.hideLabel else fold.showLabel).ifBlank { stringResource(R.string.fold_unnamed) })
    val warns = remember(fold) { fold.warns }
    FoldCard(label, holds(fold.blocks, warns), warns, open, { folds.turn(path) }, modifier) {
        BlockColumn(fold.blocks, actions)
    }
}

/** A fold's card with the usual heading: its name, what it holds, and + or −. */
@Composable
internal fun FoldCard(
    label: String,
    holds: String,
    warns: Boolean,
    open: Boolean,
    onTurn: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val ink = if (warns) warningInk() else colors.primary
    FoldShell(warns, open, onTurn, modifier, {
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(start = FoldIndent, end = FoldEndIndent, top = 10.dp, bottom = 10.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                val spoken = remember(label) { AnnotatedString(label) }
                Text(
                    label.uppercase(),
                    Modifier.spokenAs(label).semantics { if (!hasBars(label)) text = spoken },
                    color = ink,
                    fontFamily = FactFont,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                )
                if (holds.isNotEmpty()) {
                    Text(
                        holds,
                        color = if (warns) ink.copy(alpha = 0.75f) else colors.onSurfaceVariant,
                        fontFamily = FactFont,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        letterSpacing = 0.4.sp,
                    )
                }
            }
            Box(Modifier.size(28.dp).border(1.5.dp, ink, CircleShape), Alignment.Center) {
                Glyph(if (open) Glyphs.MINUS else Glyphs.PLUS, null, size = 14.dp, color = ink)
            }
        }
    }, content)
}

/**
 * The card of a fold: the [heading], which answers the touch when there is [onTurn], and when [open] what it holds, with the band down its whole
 * left side; the content's text starts where the heading's does. No closing line. Opened out as rows ([LocalFlatFold]),
 * it is the top of the card, and the rows below draw the rest ([foldFrames]).
 */
@Composable
internal fun FoldShell(
    warns: Boolean,
    open: Boolean,
    onTurn: (() -> Unit)?,
    modifier: Modifier,
    heading: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val flat = LocalFlatFold.current
    val state = stringResource(if (open) R.string.fold_open else R.string.fold_closed)
    val ground = foldGround(warns)
    val band = MaterialTheme.colorScheme.outline
    Column(
        modifier.fillMaxWidth()
            .clip(if (open && flat) FoldTop else FoldShape)
            .background(ground)
            .drawBehind { foldBand(warns, band, 0f, size.width) },
    ) {
        val touch = if (onTurn ==
            null
        ) {
            Modifier
        } else {
            Modifier.clickable(role = Role.Button, onClick = onTurn).semantics { stateDescription = state }
        }
        Box(touch) { heading() }
        if (open && !flat) {
            CompositionLocalProvider(LocalFlatFold provides false, LocalGround provides ground) {
                Box(Modifier.padding(start = FoldIndent, end = FoldEndIndent, top = 4.dp, bottom = 16.dp)) { content() }
            }
        }
    }
}

/** Where a fold's text starts, from the card's edge: after the band. */
internal val FoldIndent = 24.dp

/** The room at the other side of a fold's card. */
internal val FoldEndIndent = 12.dp

private val FoldShape = RoundedCornerShape(8.dp)
private val FoldTop = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
private val FoldBottom = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)

/** The band of a fold's card from [left], [width] wide: plain, or striped when the fold warns. */
private fun DrawScope.foldBand(warns: Boolean, band: Color, left: Float, width: Float) {
    val wide = 8.dp.toPx()
    val x = if (layoutDirection == LayoutDirection.Ltr) left else left + width - wide
    if (warns) hazard(x, wide) else drawRect(band, Offset(x, 0f), Size(wide, size.height))
}

/**
 * The part of the open folds' cards beside a row of the page that lies inside them ([frames], the outermost first): each
 * fold's ground and band, the inner ones set in where their fold's text starts. [closing] rounds off the innermost: it
 * is the bottom of that fold's card.
 */
@Composable
internal fun Modifier.foldFrames(frames: List<FoldFrame>, closing: Boolean = false): Modifier {
    if (frames.isEmpty()) return this
    val plain = foldGround(warns = false)
    val warning = foldGround(warns = true)
    val band = MaterialTheme.colorScheme.outline
    return drawBehind {
        frames.forEachIndexed { depth, frame ->
            val start = FoldIndent.toPx() * depth
            val end = FoldEndIndent.toPx() * depth
            val left = if (layoutDirection == LayoutDirection.Ltr) start else end
            val width = size.width - start - end
            val ground = if (frame.warns) warning else plain
            if (closing && depth == frames.lastIndex) {
                val outline = FoldBottom.createOutline(Size(width, size.height), layoutDirection, this)
                translate(left = left) {
                    clipPath(androidx.compose.ui.graphics.Path().apply { addOutline(outline) }) {
                        drawRect(ground, size = Size(width, size.height))
                        foldBand(frame.warns, band, 0f, width)
                    }
                }
            } else {
                drawRect(ground, Offset(left, 0f), Size(width, size.height))
                foldBand(frame.warns, band, left, width)
            }
        }
    }
}

/** Yellow and black stripes, like tape across a door. */
private fun DrawScope.hazard(x: Float, width: Float) {
    drawRect(HazardBlack, Offset(x, 0f), Size(width, size.height))
    val stripe = 6.dp.toPx()
    clipRect(x, 0f, x + width, size.height) {
        var y = -width
        while (y < size.height) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(x, y + stripe)
                lineTo(x + width, y)
                lineTo(x + width, y + stripe)
                lineTo(x, y + 2 * stripe)
                close()
            }
            drawPath(path, HazardYellow)
            y += 2 * stripe
        }
    }
}

/** "RESTRICTED · 1 TABLE · 340 WORDS": what a fold holds, in a few words. */
@Composable
internal fun holds(blocks: List<Block>, warns: Boolean): String {
    val contents = remember(blocks) { foldContents(blocks) }
    return listOfNotNull(
        stringResource(R.string.fold_restricted).takeIf { warns },
        contents.tables.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.fold_tables, it, it) },
        contents.pictures.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.fold_pictures, it, it) },
        contents.words.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.fold_words, it, it) },
    ).joinToString(" · ")
}
