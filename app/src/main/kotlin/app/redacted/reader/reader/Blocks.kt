package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.designsystem.BookFont
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.R
import app.redacted.reader.model.Block
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.Span

private val Corner = RoundedCornerShape(8.dp)
private val BookText = TextStyle(fontFamily = BookFont, fontSize = 18.sp, lineHeight = 29.sp)

/** Every quote, list and fold takes some width. Beyond this many inside each other, no room is left for words. */
private const val DEEPEST = 6
private val LocalDepth = compositionLocalOf { 0 }

/** What can be tapped inside an article. */
class BlockActions(val onLink: (LinkTarget) -> Unit, val onOpenOriginal: () -> Unit)

@Composable
fun BlockView(block: Block, actions: BlockActions, modifier: Modifier = Modifier) {
    when (block) {
        is Block.Heading -> SpanText(
            block.spans,
            actions,
            modifier.padding(top = 12.dp).semantics { heading() },
            MaterialTheme.typography.run { if (block.level <= 2) headlineSmall else titleLarge }
                .copy(fontFamily = BookFont),
        )
        is Block.Paragraph -> SpanText(block.spans, actions, modifier)
        is Block.Quote -> Quote(block, actions, modifier)
        is Block.ListBlock -> BulletList(block, actions, modifier)
        is Block.Collapsible -> Fold(block, actions, modifier)
        is Block.Image -> Picture(block, actions, modifier)
        is Block.Code -> Text(block.text, modifier, fontFamily = FactFont, fontSize = 14.sp)
        Block.Divider -> HorizontalDivider(modifier.padding(vertical = 8.dp))
        is Block.Table, is Block.Tabs, is Block.Footnotes, is Block.Unsupported -> NotYet(actions, modifier)
    }
}

@Composable
private fun BlockColumn(blocks: List<Block>, actions: BlockActions, modifier: Modifier = Modifier) {
    val depth = LocalDepth.current + 1
    if (depth > DEEPEST) return NotYet(actions, modifier)
    CompositionLocalProvider(LocalDepth provides depth) {
        Column(modifier, Arrangement.spacedBy(16.dp)) { blocks.forEach { BlockView(it, actions) } }
    }
}

@Composable
private fun SpanText(
    spans: List<Span>,
    actions: BlockActions,
    modifier: Modifier = Modifier,
    style: TextStyle = BookText,
) {
    val link = SpanStyle(MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    Text(remember(spans, link, actions) { spans.toAnnotatedString(link, actions.onLink) }, modifier, style = style)
}

@Composable
private fun Quote(quote: Block.Quote, actions: BlockActions, modifier: Modifier) {
    val line = MaterialTheme.colorScheme.outline
    BlockColumn(
        quote.blocks,
        actions,
        modifier.drawBehind {
            val x = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - 4.dp.toPx()
            drawRect(line, Offset(x, 0f), Size(4.dp.toPx(), size.height))
        }.padding(start = 20.dp, top = 4.dp, bottom = 4.dp),
    )
}

@Composable
private fun BulletList(list: Block.ListBlock, actions: BlockActions, modifier: Modifier) {
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        list.items.forEachIndexed { index, item ->
            Row {
                Text(if (list.ordered) "${index + 1}." else "•", Modifier.widthIn(min = 28.dp), style = BookText)
                BlockColumn(item, actions)
            }
        }
    }
}

/** A part the reader opens and closes. */
@Composable
private fun Fold(fold: Block.Collapsible, actions: BlockActions, modifier: Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    val state = stringResource(if (open) R.string.fold_open else R.string.fold_closed)
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer, Corner)) {
        Text(
            (if (open) fold.hideLabel else fold.showLabel).ifBlank { stringResource(R.string.fold_unnamed) },
            Modifier.fillMaxWidth()
                .clickable(role = Role.Button) { open = !open }
                .semantics { stateDescription = state }
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        if (open) BlockColumn(fold.blocks, actions, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp))
    }
}

@Composable
private fun Picture(picture: Block.Image, actions: BlockActions, modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, Corner).padding(16.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.picture),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
        )
        if (picture.caption.isNotEmpty()) {
            SpanText(picture.caption, actions, style = MaterialTheme.typography.bodyMedium)
        }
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
