package app.redacted.reader.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.redacted.reader.designsystem.BookFont
import app.redacted.reader.designsystem.fill
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Section
import app.redacted.reader.model.classBars
import app.redacted.reader.model.fileNumber
import app.redacted.reader.model.footnotes
import app.redacted.reader.model.minutesLeft
import app.redacted.reader.model.outline
import app.redacted.reader.model.partLinked
import app.redacted.reader.model.sectionMinutes
import app.redacted.reader.model.startOfPart
import app.redacted.reader.model.wordsBefore
import kotlinx.coroutines.launch

/** Lines longer than this are hard to follow, so wide screens keep a margin. */
private val WidestText = 640.dp

/** From this many minutes on, the outline says how long each section takes. */
private const val LONG_FILE = 30
private val JustNumber = Regex("""SCP-\S+""")

/** The text, the bar that says where in it the reader is, and the sheet with its outline and the page's colors. */
@Composable
internal fun ArticleView(
    article: Article,
    settings: ReaderSettings,
    onChange: SettingsChange,
    onTry: SettingsChange,
    onRefer: (slug: String) -> Unit,
    onWeb: (url: String) -> Unit,
    onSite: () -> Unit,
    sheet: SheetTab?,
    onOriginal: (hint: String?) -> Unit = {},
    onVideo: (Block.Video, name: String) -> Unit = { _, _ -> },
    onRetrieve: suspend () -> Unit = {},
    /** Whether the bars above and below the page show. */
    bars: Boolean = true,
    onBars: (Boolean) -> Unit = {},
    /** Where the file opens; null for its start. */
    resume: Resume? = null,
    onReached: (ReachedPlace) -> Unit = {},
    onSheet: (SheetTab?) -> Unit,
) {
    val density = LocalDensity.current
    val folds = rememberSaveable(saver = Folds.Saver) { Folds.of(resume?.folds.orEmpty()) }
    val backtrack = rememberSaveable(saver = Backtrack.Saver) { Backtrack() }
    val showing by rememberUpdatedState(bars)
    // The bar of the place below the page: not at first, where the page should read clean, but once the reader
    // brings the bars back, or jumps.
    var placeBar by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable(stateSaver = NoteSaver) { mutableStateOf<Pair<Int, String>?>(null) }
    val notes = remember(article) { footnotes(article.blocks) }
    val top = remember { floatArrayOf(0f) }
    // The number stands in the bar at the top already.
    val named = !JustNumber.matches(article.title)
    // Pages saved before class bars were kept in their place have the bar only as the page's class. A bar the page hides
    // in a fold stays there.
    val bar = remember(article) { article.acs?.takeIf { classBars(article.blocks).isEmpty() } }
    // What stands above the first block: the class bar and the name.
    val titles = listOf(bar != null, named).count { it }
    val known = known(article, folds)
    val sections = remember(known) { outline(known.blocks) }
    // An open fold's blocks are rows of their own: the list holds rows, the article blocks.
    val rows by remember(article, folds) { derivedStateOf { pageRows(article.blocks) { folds.isOpen(it) } } }
    val style = LocalPageStyle.current
    val place = rememberReadingPlace(type = Triple(style, density.density, density.fontScale)) {
        resume?.placeIn(rows, titles) ?: Place(0, 0f)
    }
    KeepsPlace(place, titles, folds, rows, onReached)

    // The article's block at an item of the list: below 0 for what stands above the blocks, past the last for the end.
    fun blockAt(item: Int): Int = (item - titles).let { row ->
        if (row <
            0
        ) {
            row
        } else {
            rows.getOrNull(row)?.path?.first() ?: article.blocks.size
        }
    }
    val current by remember(sections, titles) { derivedStateOf { sections.at(blockAt(place.list.firstVisibleItemIndex)) } }
    val scope = rememberCoroutineScope()

    val edges = rememberEdges(place.list)

    fun jump(section: Section) {
        val opened = folds.reveal(section.path) { place.list.dispatchRawDelta(it - top[0]) }
        backtrack.jumped(place.here.copy(opened = opened))
        onBars(true)
        placeBar = true
        onSheet(null)
        scope.launch {
            // The row of the section itself, now that its folds are open; through tabs, the row that holds them.
            val row = rows.rowOf(section.path)
            val target = Place((if (row >= 0) row else section.path.first()) + titles, 0f)
            // Folds that open on the way shift the page: then straight there.
            if (opened.isEmpty()) edges.travel(place.list) { place.list.glideTo { place.goTo(target) } } else place.goTo(target)
        }
    }

    // The place bar and the buttons above it come and go together.
    val offersEdges = bars && placeBar

    fun leave(go: suspend () -> Unit) {
        // A second tap on the way: the page is going there already.
        if (edges.travels) return
        backtrack.jumped(place.here)
        scope.launch { edges.travel(place.list) { place.list.glideTo(go) } }
    }

    suspend fun goBack(to: Place) {
        folds.close(to.opened)
        // The closed fold has its old height again after it was drawn.
        if (to.opened.isNotEmpty()) {
            repeat(2) { withFrameNanos { } }
            place.goTo(to)
        } else {
            edges.travel(place.list) { place.list.glideTo { place.goTo(to) } }
        }
    }

    var sound by rememberSaveable { mutableStateOf<String?>(null) }
    val actions = remember(article, settings.otherPictures) {
        BlockActions(
            onLink = { target ->
                when (target) {
                    is LinkTarget.File -> onRefer(target.slug)

                    // A part of this file is on this page.
                    is LinkTarget.Web -> partLinked(target.url, article.slug)?.let(article.blocks::startOfPart)
                        ?.let { jump(Section("", listOf(it))) } ?: onWeb(target.url)

                    is LinkTarget.Audio -> sound = target.url

                    LinkTarget.None -> Unit
                }
            },
            onOpenOriginal = onOriginal,
            onVideo = onVideo,
            onRetrieve = onRetrieve,
            showOthers = settings.otherPictures,
            onShowOthers = { onChange { it.copy(otherPictures = true) } },
            onFootnote = { number, words -> note = number to words },
        )
    }
    val reading = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // At the end nothing moves anymore, but the finger still reads on.
                val screens = -(consumed.y + available.y) / place.list.layoutInfo.viewportSize.height.coerceAtLeast(1)
                backtrack.read(screens)
                // Reading on puts the bars away; going back up leaves them away, a tap brings them.
                if (screens > 0f && showing) onBars(false)
                return Offset.Zero
            }
        }
    }
    val exhibits = remember(known) { Exhibits(fileNumber(article.slug)?.let { "SCP-$it" } ?: article.title, exhibitsOf(known.blocks)) }
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalFolds provides folds, LocalExhibits provides exhibits, LocalLockedNotes provides known.lockedNotes) {
            SelectionContainer {
                LazyColumn(
                    Modifier.fillMaxSize().testTag("article").nestedScroll(reading).onPlaced { top[0] = it.positionInWindow().y }
                        .pointerInput(Unit) {
                            // Only in the middle third: near the edges a tap is meant for what is there.
                            detectShortTaps {
                                if (it.y in size.height / 3f..size.height * 2 / 3f) {
                                    placeBar = !showing
                                    onBars(!showing)
                                }
                            }
                        },
                    place.list,
                    PaddingValues(
                        start = style.margin,
                        end = style.margin,
                        top = (24.dp - style.gap).coerceAtLeast(0.dp),
                        bottom = 24.dp + (if (backtrack.canGoBack || offersEdges) BacktrackHeight else 0.dp) +
                            (if (offersEdges) PlaceBarHeight else 0.dp),
                    ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Each item brings its own gap above it: a hidden one (see [hidden]) then takes no room at all.
                    val width = Modifier.widthIn(max = WidestText).fillMaxWidth().padding(top = style.gap)
                    bar?.let { acs -> item(key = "classes") { DisableSelection { ClassBarView(acs, width) } } }
                    if (named) {
                        item(key = "title") {
                            Text(
                                article.title,
                                width.semantics {
                                    heading()
                                }.spokenAs(article.title),
                                style = style.of(MaterialTheme.typography.headlineLarge.copy(fontFamily = BookFont)),
                            )
                        }
                    }
                    itemsIndexed(rows, key = { _, row ->
                        row.key
                    }, contentType = { _, row -> if (row is BlockRow) row.block::class else row::class }) { index, row ->
                        PageRowView(
                            row,
                            remember(actions, index, titles) {
                                actions.holding(place.list, index + titles)
                            },
                            folds.mark(row.path),
                        )
                    }
                    item(key = END) { DisableSelection { EndOfFile(article, onWeb, onRefer, onSite, width) } }
                }
            }
        }
        if (!bars) {
            // While the bars are away, a thin line in the class's color says how far the reader is.
            val before = remember(article) { wordsBefore(article.blocks) }
            val read by remember(before, titles) { derivedStateOf { place.list.readShare(before, titles, rows) } }
            val color = article.classes.firstOrNull()?.main?.fill ?: MaterialTheme.colorScheme.primary
            Box(
                Modifier.align(Alignment.TopStart).testTag("progress").fillMaxWidth().height(2.dp).drawBehind {
                    drawRect(
                        color,
                        size = size.copy(
                            width =
                            size.width * read,
                        ),
                    )
                },
            )
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            OverPage(
                backtrack.canGoBack,
                edges,
                offersEdges = offersEdges && (edges.travels || !place.list.isScrollInProgress),
                onBacktrack = { backtrack.back()?.let { scope.launch { goBack(it) } } },
                onTop = { leave { place.goTo(Place(0, 0f)) } },
                onEnd = { leave { place.list.goToEnd() } },
            )
            AnimatedVisibility(offersEdges, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
                val left = remember(article) { minutesLeft(article.blocks) }
                val now by remember(left, titles) {
                    derivedStateOf { left[blockAt(place.list.firstVisibleItemIndex).coerceIn(left.indices)] }
                }
                PlaceBar(current?.title ?: article.title, now) { onSheet(SheetTab.OUTLINE) }
            }
            sound?.let { AudioBar(it, onClose = { sound = null }) }
        }
    }
    note?.let { (number, words) -> FootnoteCard(number, words, notes[number], actions) { note = null } }
    if (sheet != null) {
        val times = remember(article) {
            minutesLeft(article.blocks).takeIf { it.first() >= LONG_FILE }?.let { left ->
                SectionTimes(
                    sectionMinutes(article.blocks, sections),
                    left[blockAt(place.list.firstVisibleItemIndex).coerceIn(left.indices)],
                )
            }
        }
        ReadingSheet(sheet, onSheet, sections, current, ::jump, settings, times, onTry, onChange)
    }
}

/** The section that the block at [index] belongs to. Inside a fold nobody can tell, so there it is the fold's first. */
internal fun List<Section>.at(index: Int): Section? = lastOrNull { it.path.first() <= index }
    ?.let { last -> first { it.path.first() == last.path.first() } }

/** The open footnote card survives turning the phone. */
private val NoteSaver = Saver<Pair<Int, String>?, String>(
    save = { it?.let { (number, words) -> "$number;$words" } ?: "" },
    restore = { saved -> saved.substringBefore(';').toIntOrNull()?.let { it to saved.substringAfter(';') } },
)

/**
 * How far the reader is, from 0 to 1: the words above the top of the screen, out of all of them, as "min left"
 * counts; long blocks and short ones weigh what they hold. [before] is [wordsBefore] of the blocks, which come after
 * [titles] items.
 */
private fun LazyListState.readShare(before: List<Int>, titles: Int, rows: List<PageRow>): Float {
    val total = before.last()
    if (!canScrollForward || total == 0) return if (canScrollForward) 0f else 1f
    val first = layoutInfo.visibleItemsInfo.firstOrNull() ?: return 0f
    val row = first.index - titles
    if (row < 0) return 0f
    val block = rows.getOrNull(row)?.path?.first() ?: return 1f
    if (block >= before.lastIndex) return 1f
    // The part of the first block already above the top of the screen. An open fold is several rows, each an equal part.
    val start = rows.indexOfFirst { it.path.first() == block }
    val count = rows.count { it.path.first() == block }
    val above = (row - start + (-first.offset).toFloat() / first.size.coerceAtLeast(1)) / count
    return ((before[block] + (before[block + 1] - before[block]) * above.coerceIn(0f, 1f)) / total).coerceIn(0f, 1f)
}

/**
 * One row of the page's list (see [pageRows]), [WidestText] wide at most, with the room above it. Inside a fold the
 * card's ground fills that room too, so the card stays one.
 */
@Composable
internal fun PageRowView(row: PageRow, actions: BlockActions, modifier: Modifier = Modifier) {
    val depth = row.frames.size
    val page = LocalPageStyle.current
    val framed = modifier.widthIn(max = WidestText).fillMaxWidth().foldFrames(row.frames, closing = row is FoldEnd)
    when (row) {
        is BlockRow -> CompositionLocalProvider(
            LocalPath provides row.path,
            LocalSiblings provides row.siblings,
            LocalFlatFold provides row.flat,
            LocalGround provides (row.frames.lastOrNull()?.let { foldGround(it.kind) } ?: Color.Unspecified),
        ) {
            val gap = if (depth == 0) {
                page.gap
            } else if (row.first) {
                4.dp
            } else {
                page.gap
            }
            BlockView(row.block, actions, framed.padding(start = row.frames.start(), end = row.frames.end(), top = gap))
        }

        is FoldEnd -> Box(framed.height(16.dp))
    }
}
