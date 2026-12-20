package app.redacted.reader.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.redacted.reader.designsystem.BookFont
import app.redacted.reader.model.Article
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Section
import app.redacted.reader.model.minutes
import app.redacted.reader.model.outline
import kotlinx.coroutines.launch

/** Lines longer than this are hard to follow, so wide screens keep a margin. */
private val WidestText = 640.dp
private val JustNumber = Regex("""SCP-\S+""")

/** The text, the bar that says where in it the reader is, and the sheet with its outline and the page's colors. */
@Composable
internal fun ArticleView(
    article: Article,
    settings: ReaderSettings,
    onChange: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onRefer: (slug: String) -> Unit,
    onWeb: (url: String) -> Unit,
    onSite: () -> Unit,
    sheet: SheetTab?,
    onSheet: (SheetTab?) -> Unit,
) {
    val place = rememberReadingPlace()
    val folds = rememberSaveable(saver = Folds.Saver) { Folds() }
    val backtrack = rememberSaveable(saver = Backtrack.Saver) { Backtrack() }
    var barShows by rememberSaveable { mutableStateOf(false) }
    val top = remember { floatArrayOf(0f) }
    // The number stands in the bar at the top already.
    val titles = if (JustNumber.matches(article.title)) 0 else 1
    val sections = remember(article) { outline(article.blocks) }
    val current by remember(sections, titles) { derivedStateOf { sections.at(place.list.firstVisibleItemIndex - titles) } }
    val scope = rememberCoroutineScope()

    fun jump(section: Section) {
        backtrack.jumped(place.here)
        barShows = true
        onSheet(null)
        folds.reveal(section.path) { place.list.dispatchRawDelta(it - top[0]) }
        scope.launch { place.goTo(Place(section.path.first() + titles, 0f)) }
    }

    val actions = remember(article, settings.otherPictures) {
        BlockActions(
            onLink = { target ->
                when (target) {
                    is LinkTarget.File -> onRefer(target.slug)
                    is LinkTarget.Web -> onWeb(target.url)
                    LinkTarget.None -> Unit
                }
            },
            onOpenOriginal = { onWeb(article.sourceUrl) },
            showOthers = settings.otherPictures,
            onShowOthers = { onChange { it.copy(otherPictures = true) } },
        )
    }
    val reading = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val screens = -consumed.y / place.list.layoutInfo.viewportSize.height.coerceAtLeast(1)
                backtrack.read(screens)
                if (screens != 0f) barShows = screens < 0
                return Offset.Zero
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalFolds provides folds) {
            LazyColumn(
                Modifier.fillMaxSize().testTag("article").nestedScroll(reading).onPlaced { top[0] = it.positionInWindow().y },
                place.list,
                PaddingValues(horizontal = 24.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val width = Modifier.widthIn(max = WidestText).fillMaxWidth()
                if (titles > 0) {
                    item(key = "title") { Text(article.title, width, fontFamily = BookFont, style = MaterialTheme.typography.headlineLarge) }
                }
                itemsIndexed(article.blocks, key = { index, _ -> index }) { index, block ->
                    CompositionLocalProvider(LocalPath provides listOf(index)) {
                        BlockView(block, remember(actions, index, titles) { actions.holding(place.list, index + titles) }, width)
                    }
                }
                item(key = "end") { EndOfFile(article, onWeb, onRefer, onSite, width) }
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedVisibility(backtrack.canGoBack, enter = fadeIn(), exit = fadeOut()) {
                BacktrackButton { backtrack.back()?.let { scope.launch { place.goTo(it) } } }
            }
            AnimatedVisibility(barShows, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
                val left by remember(article, titles) {
                    derivedStateOf { minutes(article.blocks.drop((place.list.firstVisibleItemIndex - titles).coerceAtLeast(0))) }
                }
                PlaceBar(current?.title ?: article.title, left) { onSheet(SheetTab.OUTLINE) }
            }
        }
    }
    if (sheet != null) {
        ReadingSheet(sheet, onSheet, sections, current, ::jump, settings.theme) { theme -> onChange { it.copy(theme = theme) } }
    }
}

/** The section that the block at [index] belongs to. Inside a fold nobody can tell, so there it is the fold's first. */
internal fun List<Section>.at(index: Int): Section? = lastOrNull { it.path.first() <= index }
    ?.let { last -> first { it.path.first() == last.path.first() } }
