package app.redacted.reader.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.ViewerGround
import app.redacted.reader.designsystem.ViewerInk
import app.redacted.reader.model.Block
import app.redacted.reader.model.pictureAddress
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** The room for pictures that share one, until the first of them is there. */
private const val FIRST_ROOM = 4f / 3f
private val Rooms = 0.6f..2.5f

/** Two pictures over each other with a line between them: a drag sideways, anywhere on them, moves it. */
@Composable
internal fun CompareView(compare: Block.Compare, actions: BlockActions, modifier: Modifier = Modifier) =
    PictureFrame(compare.caption, listOf(compare.first.credit, compare.second.credit), actions, modifier) {
        TogetherHere(listOf(compare.first, compare.second), actions) { loader ->
            var line by rememberSaveable { mutableFloatStateOf(0.5f) }
            var wide by remember { mutableIntStateOf(1) }
            val room = rememberRoom(actions)
            val drag = rememberDraggableState { line = (line + it / wide).coerceIn(0f, 1f) }
            val said = stringResource(R.string.compare_said)
            Box(
                room.modifier.onPlaced { wide = it.size.width.coerceAtLeast(1) }.testTag("compare")
                    .draggable(drag, Orientation.Horizontal)
                    .semantics {
                        contentDescription = said
                        progressBarRangeInfo = ProgressBarRangeInfo(line, 0f..1f)
                        setProgress {
                            line = it.coerceIn(0f, 1f)
                            true
                        }
                    },
                AbsoluteAlignment.CenterLeft,
            ) {
                SharedPicture(
                    compare.second,
                    loader,
                    Modifier.fillMaxSize().semantics {
                        isTraversalGroup = true
                        traversalIndex = 1f
                    },
                )
                SharedPicture(
                    compare.first,
                    loader,
                    Modifier.fillMaxSize().drawWithContent { clipRect(right = size.width * line) { this@drawWithContent.drawContent() } },
                    room::fit,
                )
                Handle(
                    Modifier.absoluteOffset {
                        IntOffset((wide * line - HANDLE.toPx() / 2).roundToInt(), 0)
                    }.width(HANDLE).fillMaxHeight(),
                )
            }
        }
    }

private val HANDLE = 44.dp

/** The line between two pictures, with a round handle in its middle. */
@Composable
private fun Handle(modifier: Modifier) = Box(modifier, Alignment.Center) {
    Canvas(Modifier.width(2.dp).fillMaxHeight()) { drawRect(ViewerInk) }
    Row(
        Modifier.size(HANDLE).background(ViewerInk, CircleShape),
        Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        Glyph(Glyphs.BACK, null, size = 12.dp, color = ViewerGround)
        Glyph(Glyphs.NEXT, null, size = 12.dp, color = ViewerGround)
    }
}

/** Pictures that take turns in one place: a swipe or an arrow goes on, and the bar says which this is. */
@Composable
internal fun PictureRowView(row: Block.PictureRow, actions: BlockActions, modifier: Modifier = Modifier) {
    val pages = rememberPagerState { row.pictures.size }
    PictureFrame(row.caption, listOf(row.pictures[pages.currentPage].credit), actions, modifier) {
        TogetherHere(row.pictures, actions) { loader ->
            val room = rememberRoom(actions)
            var enlarged by rememberSaveable { mutableStateOf<Int?>(null) }
            HorizontalPager(pages, room.modifier.testTag("row"), beyondViewportPageCount = 1) { page ->
                val picture = row.pictures[page]
                SharedPicture(
                    picture,
                    loader,
                    Modifier.fillMaxSize().clickable(onClickLabel = stringResource(R.string.enlarge), role = Role.Image) {
                        enlarged = page
                    },
                    if (page == 0) room::fit else null,
                )
            }
            RowBar(pages.currentPage, row.pictures.size, pages::animateScrollToPage)
            enlarged?.let { Enlarged(row.pictures[it], actions, loader) { enlarged = null } }
        }
    }
}

@Composable
private fun RowBar(at: Int, count: Int, onTurn: suspend (Int) -> Unit) {
    val scope = rememberCoroutineScope()
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        IconButton({
            scope.launch { onTurn(at - 1) }
        }, enabled = at > 0) { Glyph(Glyphs.BACK, stringResource(R.string.previous_picture), size = 16.dp) }
        Text(
            stringResource(R.string.picture_of, at + 1, count),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontFamily = FactFont,
            fontSize = 12.sp,
            letterSpacing = 1.sp,
        )
        IconButton({
            scope.launch { onTurn(at + 1) }
        }, enabled = at < count - 1) { Glyph(Glyphs.NEXT, stringResource(R.string.next_picture), size = 16.dp) }
    }
}

/** Pictures that belong together: when one of them lies elsewhere than on the wiki, all wait for the reader's one word. */
@Composable
private fun TogetherHere(pictures: List<Block.Image>, actions: BlockActions, content: @Composable (ImageLoader) -> Unit) {
    var wanted by rememberSaveable { mutableStateOf(false) }
    val far = remember(pictures) { pictures.mapNotNull { pictureAddress(it.src) }.filterNot { it.onWiki }.map { it.host }.distinct() }
    val loader = LocalPictures.current
    when {
        loader == null -> CannotShow(onRetry = null)
        far.isEmpty() || wanted || actions.showOthers -> content(loader)
        else -> Elsewhere(far.joinToString(), { wanted = true }, actions.onShowOthers)
    }
}

/** The room that pictures share, as high as the first of them needs. */
private class SharedRoom(private val actions: BlockActions, start: Float, private val onFit: (Float) -> Unit) {
    var proportions by mutableFloatStateOf(start)
        private set
    private var place: LayoutCoordinates? = null

    val modifier get() = Modifier.then(PictureWidths).fillMaxWidth().onPlaced { place = it }.aspectRatio(proportions)

    /** The first picture is so much wider than high: its room follows, and what is being read below stays where it is. */
    fun fit(actual: Float) {
        val room = actual.coerceIn(Rooms)
        place?.let { now ->
            val more = now.size.width / room - now.size.height
            if (abs(more) > 0.5f) actions.onResize(now, more)
        }
        proportions = room
        onFit(room)
    }
}

/** Says how large pictures would like to be, as a table asks before it draws them: a row of them can't tell by itself. */
private object PictureWidths : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val pictures = measurable.measure(constraints)
        return layout(pictures.width, pictures.height) { pictures.placeRelative(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = SmallestPicture.roundToPx()

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int) = PictureColumn.roundToPx()

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int) =
        maxIntrinsicHeight(measurable, width)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int) =
        measurable.maxIntrinsicHeight(if (width == Constraints.Infinity) PictureColumn.roundToPx() else width)
}

@Composable
private fun rememberRoom(actions: BlockActions): SharedRoom {
    var known by rememberSaveable { mutableFloatStateOf(FIRST_ROOM) }
    return remember(actions) { SharedRoom(actions, known) { known = it } }
}

/** One of the pictures that share a room, whole in the middle of it. */
@Composable
private fun SharedPicture(picture: Block.Image, loader: ImageLoader, modifier: Modifier, onProportions: ((Float) -> Unit)? = null) {
    var tries by remember { mutableIntStateOf(0) }
    var state by remember(tries) { mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty) }
    val url = remember(picture.src) { pictureAddress(picture.src)?.url }
    val description = picture.altText ?: stringResource(R.string.picture)
    Box(modifier, Alignment.Center) {
        if (url == null || state is AsyncImagePainter.State.Error) {
            CannotShow(if (url == null) null else ({ tries++ }))
        } else {
            AsyncImage(
                model = url,
                contentDescription = description,
                imageLoader = loader,
                modifier = Modifier.fillMaxSize(),
                onState = {
                    state = it
                    if (it is AsyncImagePainter.State.Success) {
                        it.painter.intrinsicSize.proportions()?.let { now ->
                            onProportions?.invoke(now)
                        }
                    }
                },
            )
            if (state !is AsyncImagePainter.State.Success) Declassifying(Modifier.matchParentSize())
        }
    }
}
