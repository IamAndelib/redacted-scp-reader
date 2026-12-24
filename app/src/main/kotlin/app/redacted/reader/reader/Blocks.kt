package app.redacted.reader.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.BookFont
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.designsystem.litLink
import app.redacted.reader.model.Block
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.Span
import app.redacted.reader.model.isFact
import app.redacted.reader.model.mapText
import app.redacted.reader.model.named
import app.redacted.reader.model.plainText

internal val BookText = TextStyle(fontFamily = BookFont, fontSize = TextSize.STORY, lineHeight = 29.sp)
private val FactText = TextStyle(fontFamily = FactFont, fontSize = TextSize.PLAIN, lineHeight = 23.sp)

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
    /** A video's card was tapped: the video, and whose it is ("SCP-506 · YOUTUBE"). */
    val onVideo: (Block.Video, name: String) -> Unit = { _, _ -> },
    /** Asks the wiki for the part of the file that is missing, and comes back with its answer. */
    val onRetrieve: suspend () -> Unit = {},
    /** The next of the pages behind the tabs at this place; null where only the tabs themselves can turn. */
    val onPage: ((tabs: List<Int>, page: Int) -> Unit)? = null,
    /** How many sections the outline has. */
    val sections: Int = 0,
    val onOutline: () -> Unit = {},
    /** Whether the page has words with this mark, for links to them. */
    val leads: (mark: String) -> Boolean = { true },
)

@Composable
fun BlockView(block: Block, actions: BlockActions, modifier: Modifier = Modifier) {
    when (block) {
        is Block.Heading -> SectionName(block.spans, actions, modifier)

        is Block.Paragraph -> Paragraph(block, actions, modifier)

        is Block.Quote -> Quote(block, actions, modifier)

        is Block.Notice -> NoticeCard(block, actions, modifier)

        is Block.ListBlock -> BulletList(block, actions, modifier)

        is Block.Collapsible -> Fold(block, actions, modifier)

        is Block.Image -> Picture(block, actions, modifier)

        is Block.Compare -> CompareView(block, actions, modifier)

        is Block.PictureRow -> PictureRowView(block, actions, modifier)

        is Block.Code -> CodeView(block, modifier)

        Block.Contents -> OutlineLine(actions.sections, actions.onOutline, modifier)

        Block.Divider -> HorizontalDivider(modifier.padding(vertical = 8.dp))

        is Block.Footnotes -> FootnoteList(block, actions, modifier)

        is Block.Table -> TableBlock(block, actions, modifier)

        is Block.Tabs -> TabsView(block, actions, modifier)

        is Block.Log -> LogView(block, actions, modifier)

        is Block.Clipping -> ClippingView(block, actions, modifier)

        is Block.Framed -> BlockColumn(block.blocks, actions, modifier)

        // Labels, not words of the file: left out when the text around them is copied.
        is Block.ClassBar -> DisableSelection { ClassBarView(block.acs, modifier) }

        is Block.Unsupported -> DisableSelection { NotYet(block, actions, modifier) }

        is Block.Video -> DisableSelection { VideoCard(block, actions, modifier) }

        is Block.Sound -> DisableSelection { SoundCard(block, actions, modifier) }

        is Block.Footage -> DisableSelection { FootageCard(block, actions, modifier) }

        is Block.Live -> DisableSelection { LiveCard(block, actions, modifier) }

        is Block.Part -> DisableSelection { PartLine(block, actions.onRetrieve, modifier) }
    }
}

@Composable
internal fun BlockColumn(blocks: List<Block>, actions: BlockActions, modifier: Modifier = Modifier) =
    BlockColumn(blocks, actions, modifier, LocalPageStyle.current.gap)

/** What a chosen tab holds. */
@Composable
internal fun TabContent(blocks: List<Block>, actions: BlockActions) = BlockColumn(blocks, actions)

/** The blocks of a table's cell, closer together. */
@Composable
internal fun BlockColumnTight(blocks: List<Block>, actions: BlockActions) = BlockColumn(blocks, actions, Modifier, 8.dp)

@Composable
internal fun BlockColumn(blocks: List<Block>, actions: BlockActions, modifier: Modifier, gap: Dp) {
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
    fontSize = TextSize.FINE,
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
    val read = LocalPageStyle.current.let { page -> remember(page, style) { page.of(style) } }
    val link = SpanStyle(MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    // Its blocks overlap a little: side by side, a line of the page would show between them.
    val bar = SpanStyle(style.color.takeOrElse { LocalContentColor.current }, letterSpacing = (-0.05).em)
    val lit = litLink()
    val tapped = rememberTappedLink()
    val swaps = rememberSwaps(spans)
    val drawn = remember(spans, link, bar, actions, lit, tapped.number, swaps) {
        val touch = LinkTouch(lit, tapped.number, tapped::tap)
        spans.toAnnotatedString(link, bar, actions.onFootnote, touch = touch, swaps = swaps, leads = actions.leads, onLink = actions.onLink)
    }
    val redacted = stringResource(R.string.redacted)
    val footnote = stringResource(R.string.footnote_said)
    val said = remember(spans, aloud, redacted, footnote, actions, swaps) {
        if (aloud === spans && !hasBars(drawn.text) && !spans.hasFootnote()) {
            null
        } else {
            aloud.mapText {
                spoken(it, redacted)
            }.toAnnotatedString(onFootnote = actions.onFootnote, footnote = {
                footnote.format(it)
            }, swaps = swaps, leads = actions.leads, onLink = actions.onLink)
        }
    }
    var laid by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        drawn,
        (if (said == null) modifier else modifier.semantics { text = said }).dottedLines(drawn, link.color) { laid },
        onTextLayout = { laid = it },
        style = read,
    )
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
            modifier.sideLine(line, 2.dp).padding(vertical = 4.dp),
        )
    }
}

@Composable
private fun BulletList(list: Block.ListBlock, actions: BlockActions, modifier: Modifier) {
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        list.items.forEachIndexed { index, item ->
            Row {
                if (list.marked) {
                    Text(
                        if (list.ordered) "${index + 1}." else "•",
                        Modifier.widthIn(min = 28.dp),
                        style = LocalPageStyle.current.letters(BookText),
                    )
                }
                CompositionLocalProvider(LocalPath provides LocalPath.current + index) { BlockColumn(item, actions) }
            }
        }
    }
}
