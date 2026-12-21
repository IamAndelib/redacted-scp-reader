package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import app.redacted.reader.designsystem.HazardBlack
import app.redacted.reader.designsystem.HazardYellow
import app.redacted.reader.designsystem.warningGround
import app.redacted.reader.designsystem.warningInk
import app.redacted.reader.model.foldContents
import app.redacted.reader.model.foldTitle
import app.redacted.reader.model.isWarning
import app.redacted.reader.model.withheldAt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.designsystem.BookFont
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.R
import app.redacted.reader.model.Block
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.Span
import app.redacted.reader.model.isFact
import app.redacted.reader.model.mapText
import app.redacted.reader.model.named
import app.redacted.reader.model.plainText

private val Corner = RoundedCornerShape(8.dp)
internal val BookText = TextStyle(fontFamily = BookFont, fontSize = 18.sp, lineHeight = 29.sp)
private val FactText = TextStyle(fontFamily = FactFont, fontSize = 13.sp, lineHeight = 21.sp)

/** Every quote, list and fold takes some width. Beyond this many inside each other, no room is left for words. */
private const val DEEPEST = 6
private val LocalDepth = compositionLocalOf { 0 }

/** Quotes are someone else's words: nothing in them is the name of a section. */
internal val LocalQuoted = compositionLocalOf { false }

/** The style of plain paragraphs here: the book's, or smaller inside a table. */
internal val LocalBodyText = compositionLocalOf { BookText }

/** What can happen inside an article. */
data class BlockActions(
    val onLink: (LinkTarget) -> Unit,
    /** Opens the original page, at the part [hint] points to when it can be found. */
    val onOpenOriginal: (hint: String?) -> Unit,
    /** Whether pictures from other servers than the wiki's load by themselves. */
    val showOthers: Boolean = false,
    val onShowOthers: () -> Unit = {},
    /** A picture at this place is about to become so much higher. */
    val onResize: (LayoutCoordinates, more: Float) -> Unit = { _, _ -> },
    /** A footnote's number was tapped: the number and the words it belongs to. */
    val onFootnote: (number: Int, words: String) -> Unit = { _, _ -> },
    /** Whether clippings are plain cards, not newsprint; one choice for all of them. */
    val plainClippings: Boolean = false,
    val onPlainClippings: (Boolean) -> Unit = {},
)

@Composable
fun BlockView(block: Block, actions: BlockActions, modifier: Modifier = Modifier) {
    when (block) {
        is Block.Heading -> SectionName(block.spans, actions, modifier)
        is Block.Paragraph -> Paragraph(block, actions, modifier)
        is Block.Quote -> Quote(block, actions, modifier)
        is Block.ListBlock -> BulletList(block, actions, modifier)
        is Block.Collapsible -> Fold(block, actions, modifier)
        is Block.Image -> Picture(block, actions, modifier)
        is Block.Code -> CodeView(block, modifier)
        Block.Divider -> HorizontalDivider(modifier.padding(vertical = 8.dp))
        is Block.Footnotes -> FootnoteList(block, actions, modifier)
        is Block.Table -> TableBlock(block, actions, modifier)
        is Block.Tabs -> TabsView(block, actions, modifier)
        is Block.ClassBar -> ClassBarView(block.acs, modifier)
        is Block.Unsupported -> NotYet(block, actions, modifier)
        is Block.Log -> LogView(block, actions, modifier)
        is Block.Clipping -> ClippingView(block, actions, modifier)
        is Block.Video -> VideoCard(block, modifier)
    }
}

@Composable
private fun BlockColumn(blocks: List<Block>, actions: BlockActions, modifier: Modifier = Modifier) = BlockColumn(blocks, actions, modifier, 16.dp)

/** What a chosen tab holds. */
@Composable
internal fun TabContent(blocks: List<Block>, actions: BlockActions) = BlockColumn(blocks, actions)

/** The blocks of a table's cell, closer together. */
@Composable
internal fun BlockColumnTight(blocks: List<Block>, actions: BlockActions) = BlockColumn(blocks, actions, Modifier, 8.dp)

@Composable
private fun BlockColumn(blocks: List<Block>, actions: BlockActions, modifier: Modifier, gap: Dp) {
    val depth = LocalDepth.current + 1
    if (depth > DEEPEST) return Withheld(1, { actions.onOpenOriginal(null) }, modifier)
    CompositionLocalProvider(LocalDepth provides depth) {
        val path = LocalPath.current
        val folds = currentFolds()
        Column(modifier) {
            var first = true
            blocks.forEachIndexed { index, block ->
                if (blocks.hidden(index)) return@forEachIndexed
                CompositionLocalProvider(LocalPath provides path + index, LocalSiblings provides blocks) {
                    BlockView(block, actions, folds.mark(path + index).padding(top = if (first) 0.dp else gap))
                }
                first = false
            }
        }
    }
}

/** Most files start a paragraph with the name of a section. It stands above the text, like a heading. */
@Composable
private fun Paragraph(block: Block.Paragraph, actions: BlockActions, modifier: Modifier) {
    val named = if (LocalQuoted.current) null else remember(block) { block.named() }
    when {
        named != null -> Column(modifier, Arrangement.spacedBy(8.dp)) {
            SectionName(named.title, actions)
            if (named.rest.plainText().isNotBlank()) SpanText(named.rest, actions)
        }
        block.isFact() -> SpanText(block.spans, actions, modifier, FactText.copy(MaterialTheme.colorScheme.onSurfaceVariant))
        else -> SpanText(block.spans, actions, modifier, LocalBodyText.current)
    }
}

internal val SectionText = TextStyle(
    fontFamily = FactFont,
    fontSize = 12.sp,
    lineHeight = 18.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 1.2.sp,
)

/** In capitals, but read out as it is written. */
@Composable
private fun SectionName(name: List<Span>, actions: BlockActions, modifier: Modifier = Modifier) = SpanText(
    remember(name) { name.mapText { it.uppercase() } },
    actions,
    modifier.padding(top = 8.dp).semantics { heading() },
    SectionText.copy(MaterialTheme.colorScheme.onSurfaceVariant),
    aloud = name,
)

/** [aloud] is what a screen reader says when it isn't what is drawn. */
@Composable
internal fun SpanText(
    spans: List<Span>,
    actions: BlockActions,
    modifier: Modifier = Modifier,
    style: TextStyle = BookText,
    aloud: List<Span> = spans,
) {
    val link = SpanStyle(MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    val bar = SpanStyle(style.color.takeOrElse { LocalContentColor.current })
    val drawn = remember(spans, link, bar, actions) { spans.toAnnotatedString(link, bar, actions.onFootnote, onLink = actions.onLink) }
    val redacted = stringResource(R.string.redacted)
    val footnote = stringResource(R.string.footnote_said)
    val said = remember(spans, aloud, redacted, footnote, actions) {
        if (aloud === spans && !hasBars(drawn.text) && !spans.hasFootnote()) {
            null
        } else {
            aloud.mapText { spoken(it, redacted) }.toAnnotatedString(onFootnote = actions.onFootnote, footnote = { footnote.format(it) }, onLink = actions.onLink)
        }
    }
    Text(drawn, if (said == null) modifier else modifier.semantics { text = said }, style = style)
}

/** For names that aren't part of the text: what a screen reader says when bars of █ are in them. */
@Composable
internal fun Modifier.spokenAs(written: String): Modifier {
    if (!hasBars(written)) return this
    val said = AnnotatedString(spoken(written, stringResource(R.string.redacted)))
    return semantics { text = said }
}

@Composable
private fun Quote(quote: Block.Quote, actions: BlockActions, modifier: Modifier) {
    val line = MaterialTheme.colorScheme.outline
    CompositionLocalProvider(LocalQuoted provides true) {
        BlockColumn(
            quote.blocks,
            actions,
            modifier.drawBehind {
                val x = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - 4.dp.toPx()
                drawRect(line, Offset(x, 0f), Size(4.dp.toPx(), size.height))
            }.padding(start = 20.dp, top = 4.dp, bottom = 4.dp),
        )
    }
}

@Composable
private fun BulletList(list: Block.ListBlock, actions: BlockActions, modifier: Modifier) {
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        list.items.forEachIndexed { index, item ->
            Row {
                Text(if (list.ordered) "${index + 1}." else "•", Modifier.widthIn(min = 28.dp), style = BookText)
                CompositionLocalProvider(LocalPath provides LocalPath.current + index) { BlockColumn(item, actions) }
            }
        }
    }
}

/** The room at each side of the page. Folds and boxes add none, so their text starts where the page's does. */
internal val PageMargin = 20.dp

/** A part the reader opens and closes: a band at the left, its name in capitals, what it holds, and + or −. */
@Composable
private fun Fold(fold: Block.Collapsible, actions: BlockActions, modifier: Modifier) {
    val folds = currentFolds()
    val path = LocalPath.current
    val open = folds.isOpen(path)
    val state = stringResource(if (open) R.string.fold_open else R.string.fold_closed)
    val label = foldTitle((if (open) fold.hideLabel else fold.showLabel).ifBlank { stringResource(R.string.fold_unnamed) })
    val warns = remember(fold) { isWarning(fold.showLabel) || isWarning(fold.hideLabel) }
    val colors = MaterialTheme.colorScheme
    val ink = if (warns) warningInk() else colors.primary
    val band = colors.outline
    val line = colors.outlineVariant
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .clip(FoldShape)
                .background(if (warns) warningGround() else colors.surfaceContainer)
                .drawBehind {
                    val width = 8.dp.toPx()
                    val x = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - width
                    if (warns) hazard(x, width) else drawRect(band, Offset(x, 0f), Size(width, size.height))
                }
                .clickable(role = Role.Button) { folds.turn(path) }
                .semantics { stateDescription = state }
                .heightIn(min = 56.dp)
                .padding(start = 24.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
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
                val holds = holds(fold.blocks, warns)
                if (holds.isNotEmpty()) Text(
                    holds,
                    color = if (warns) ink.copy(alpha = 0.75f) else colors.onSurfaceVariant,
                    fontFamily = FactFont,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    letterSpacing = 0.4.sp,
                )
            }
            Box(Modifier.size(28.dp).border(1.5.dp, ink, CircleShape), Alignment.Center) {
                Glyph(if (open) Glyphs.MINUS else Glyphs.PLUS, null, size = 14.dp, color = ink)
            }
        }
        if (open) {
            BlockColumn(
                fold.blocks,
                actions,
                Modifier.drawBehind {
                    // In the page's margin, so the text keeps the page's width.
                    val x = if (layoutDirection == LayoutDirection.Ltr) -10.dp.toPx() else size.width + 8.dp.toPx()
                    drawRect(line, Offset(x, 0f), Size(2.dp.toPx(), size.height))
                }.padding(top = 12.dp, bottom = 8.dp),
            )
        }
    }
}

private val FoldShape = RoundedCornerShape(8.dp)

/** Yellow and black stripes, like tape across a door. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.hazard(x: Float, width: Float) {
    drawRect(HazardBlack, Offset(x, 0f), Size(width, size.height))
    val stripe = 6.dp.toPx()
    clipRect(x, 0f, x + width, size.height) {
        var y = -width
        while (y < size.height) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(x, y + stripe); lineTo(x + width, y); lineTo(x + width, y + stripe); lineTo(x, y + 2 * stripe); close()
            }
            drawPath(path, HazardYellow)
            y += 2 * stripe
        }
    }
}

/** "RESTRICTED · 1 TABLE · 340 WORDS": what a fold holds, in a few words. */
@Composable
private fun holds(blocks: List<Block>, warns: Boolean): String {
    val contents = remember(blocks) { foldContents(blocks) }
    return listOfNotNull(
        stringResource(R.string.fold_restricted).takeIf { warns },
        contents.tables.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.fold_tables, it, it) },
        contents.pictures.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.fold_pictures, it, it) },
        contents.words.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.fold_words, it, it) },
    ).joinToString(" · ")
}

/** For parts of the page that the app can't draw: withheld, in the archive's voice, with the way to the original. */
@Composable
private fun NotYet(block: Block.Unsupported, actions: BlockActions, modifier: Modifier) {
    // A run of them is one card, drawn by its first; the others take no room (see [gapBefore]).
    val count = LocalSiblings.current.takeIf { LocalPath.current.isNotEmpty() }?.withheldAt(LocalPath.current.last()) ?: 1
    if (count > 0) Withheld(count, { actions.onOpenOriginal(block.hint) }, modifier)
}

/** The blocks beside the one being drawn, for those that look at their neighbors. */
internal val LocalSiblings = compositionLocalOf { emptyList<Block>() }

/** Whether the block at [index] shows nothing because a run of withheld parts before it is drawn as one card. */
internal fun List<Block>.hidden(index: Int) = withheldAt(index) == 0

@Composable
internal fun Withheld(count: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth()
            .background(colors.surfaceContainerLow, Corner)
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
        Row(
            Modifier.clickable(role = Role.Button, onClick = onOpen).heightIn(min = 48.dp),
            Arrangement.spacedBy(8.dp),
            Alignment.CenterVertically,
        ) {
            Glyph(Glyphs.FILE, null, size = 14.dp, color = colors.primary)
            Text(
                stringResource(if (count == 1) R.string.access_original else R.string.access_originals),
                color = colors.primary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** A dashed line around, as on a form where something was cut out. */
private fun Modifier.dashedBorder(color: androidx.compose.ui.graphics.Color, shape: RoundedCornerShape) = drawBehind {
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
