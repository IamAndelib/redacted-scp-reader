package app.redacted.reader.reader

import androidx.compose.foundation.background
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.LayoutCoordinates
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
    val onOpenOriginal: () -> Unit,
    /** Whether pictures from other servers than the wiki's load by themselves. */
    val showOthers: Boolean = false,
    val onShowOthers: () -> Unit = {},
    /** A picture at this place is about to become so much higher. */
    val onResize: (LayoutCoordinates, more: Float) -> Unit = { _, _ -> },
    /** A footnote's number was tapped: the number and the words it belongs to. */
    val onFootnote: (number: Int, words: String) -> Unit = { _, _ -> },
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
        is Block.Table -> TableView(block, actions, modifier)
        is Block.Tabs -> TabsView(block, actions, modifier)
        is Block.ClassBar -> ClassBarView(block.acs, modifier)
        is Block.Unsupported -> NotYet(actions, modifier)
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
    if (depth > DEEPEST) return NotYet(actions, modifier)
    CompositionLocalProvider(LocalDepth provides depth) {
        val path = LocalPath.current
        val folds = LocalFolds.current
        Column(modifier, Arrangement.spacedBy(gap)) {
            blocks.forEachIndexed { index, block ->
                CompositionLocalProvider(LocalPath provides path + index) { BlockView(block, actions, folds.mark(path + index)) }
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

/** A part the reader opens and closes. */
@Composable
private fun Fold(fold: Block.Collapsible, actions: BlockActions, modifier: Modifier) {
    val folds = LocalFolds.current
    val path = LocalPath.current
    val open = folds.isOpen(path)
    val state = stringResource(if (open) R.string.fold_open else R.string.fold_closed)
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, Corner)) {
        val label = (if (open) fold.hideLabel else fold.showLabel).ifBlank { stringResource(R.string.fold_unnamed) }
        Text(
            label,
            Modifier.spokenAs(label).fillMaxWidth()
                .clickable(role = Role.Button) { folds.turn(path) }
                .semantics { stateDescription = state }
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        if (open) BlockColumn(fold.blocks, actions, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp))
    }
}

/** For parts of the page that the app can't draw yet. */
@Composable
private fun NotYet(actions: BlockActions, modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, Corner).padding(16.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(stringResource(R.string.not_yet))
        TextButton(actions.onOpenOriginal) { Text(stringResource(R.string.open_original)) }
    }
}
