package app.redacted.reader.reader

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Transition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntRect
import androidx.compose.ui.unit.toRect
import androidx.compose.ui.util.lerp
import app.redacted.reader.R
import app.redacted.reader.archive.LocalStacks
import app.redacted.reader.archive.calledToo
import app.redacted.reader.archive.mark
import app.redacted.reader.archive.name
import app.redacted.reader.designsystem.FolderBack
import app.redacted.reader.designsystem.FolderButton
import app.redacted.reader.designsystem.FolderFront
import app.redacted.reader.designsystem.FolderTab
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.OnClassColor
import app.redacted.reader.designsystem.StampInk
import app.redacted.reader.model.Article
import app.redacted.reader.model.minutes

/** Marks the front of the folder, for tests of where it is. */
internal const val FOLDER = "folder"

/** As small as the folder is when it comes from the query field, and how far down on the screen that is. */
private const val SMALLEST = 0.06f
private const val FROM = 0.87f

/**
 * A file before it is read: its folder, which comes up at once, and the summary in it once the page is there. [onPaper]
 * tells where the summary is, because the page grows out of it.
 */
@Composable
fun OpeningScreen(
    slug: String,
    state: ReaderState,
    shown: Transition<EnterExitState>,
    onRead: () -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    from: Rect? = null,
    /** From when the text is, when the wiki couldn't be asked for a newer one. */
    copyFrom: Long? = null,
    /** Reads a file that was started from its start; [onRead] goes on in it. */
    onStart: () -> Unit = {},
    onPaper: (Rect) -> Unit = {},
) {
    val steady = state.steady()
    val file = steady.now as? ReaderState.Shown
    val article = file?.article
    val classLabel = article?.classes?.firstOrNull()
    // Until the page is there, the color the tapped folder had.
    val listed = LocalStacks.current.file(slug)
    val objectClass = if (article != null) classLabel?.main else listed.objectClass
    val motion = rememberFolderMotion(shown, ready = article != null)
    val page = MaterialTheme.colorScheme.background
    Box(
        Modifier.fillMaxSize().drawWithContent {
            drawRect(page, alpha = motion.dark.value)
            drawContent()
        },
    ) {
        // Not the keyboard: it closes while the folder comes up, and would push it around.
        Box(Modifier.windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))) {
            Desk(
                motion,
                rememberOrigin(from),
                back = { FolderBack(objectClass) },
                paper = {
                    if (article !=
                        null
                    ) {
                        Summary(article, file.revised, copyFrom, Modifier.onGloballyPositioned { onPaper(it.boundsInRoot()) })
                    }
                },
                front = {
                    Box(Modifier.testTag(FOLDER), propagateMinConstraints = true) {
                        FolderFront(
                            listed.mark ?: article?.title ?: listed.name,
                            classLabel?.let { className(it) } ?: stringResource(objectClass?.title ?: R.string.file),
                            objectClass,
                            title = listed.calledToo,
                        ) {
                            if (article != null) {
                                ReadButtons(article, file.resume, onRead, onStart)
                            } else if (steady.now is ReaderState.Problem) {
                                Problem(steady.now.kind, onRetry)
                            } else {
                                // A slow file: the folder says it is on its way, in the folder's own ink.
                                Declassifying(Modifier.fillMaxWidth(), ink = OnClassColor, words = OnClassColor, waited = steady.waited)
                            }
                        }
                    }
                },
            )
            IconButton(onBack, Modifier.padding(4.dp).graphicsLayer { alpha = motion.seen.value * motion.place.value }) {
                Glyph(Glyphs.BACK, stringResource(R.string.back))
            }
        }
    }
}

/** Reading a file, or going on in it where the reader stopped. */
@Composable
private fun ReadButtons(article: Article, resume: Resume?, onRead: () -> Unit, onStart: () -> Unit) = if (resume == null) {
    FolderButton(onRead) { Text(stringResource(R.string.read, readingTime(minutes(article.blocks)))) }
} else {
    FolderButton(onRead) { Text(stringResource(R.string.resume, readingTime(resume.minutesLeft))) }
    Box(Modifier.fillMaxWidth(), Alignment.Center) {
        TextAction(
            stringResource(R.string.from_the_start),
            onStart,
            color = OnClassColor,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        )
    }
}

@Composable
private fun Problem(kind: ProblemKind, onRetry: () -> Unit) {
    Stamp(stringResource(kind.stamp), StampInk)
    Text(stringResource(kind.message), color = OnClassColor)
    // The way back is the arrow at the top; words to tap only where there is something to retry.
    if (kind !=
        ProblemKind.NOT_FOUND
    ) {
        TextAction(stringResource(R.string.try_again), onRetry, Modifier.offset(x = -LINK_SIDE), color = OnClassColor)
    }
}

/** Where the folder comes from and goes back to. */
private sealed interface Origin {
    /** The query field, at the bottom of the screen. */
    data object Query : Origin

    /** Something on the screen that was tapped. */
    data class Tapped(val place: Rect) : Origin

    /** What was tapped is somewhere else by now. */
    data object Gone : Origin
}

/** The place counts as long as the window keeps the size it had when the file was opened. */
@Composable
private fun rememberOrigin(from: Rect?): Origin {
    val window = LocalWindowInfo.current.containerSize
    val before = rememberSaveable { window.packed() }
    return when {
        from == null -> Origin.Query
        before != window.packed() || !window.toIntRect().toRect().overlaps(from) -> Origin.Gone
        else -> Origin.Tapped(from)
    }
}

private fun IntSize.packed() = listOf(width, height)

/** Draws the whole desk so that its [folder] is on its way from [origin]. [folder] is on the screen, [corner] is the desk's. */
private fun GraphicsLayerScope.comesFrom(origin: Origin, folder: Rect, corner: Offset, motion: FolderMotion) {
    // Nothing is laid out yet.
    if (folder.isEmpty) return
    val away = 1 - motion.place.value
    alpha = motion.seen.value
    val (smallest, start) = when (origin) {
        Origin.Query -> SMALLEST to Offset(corner.x + size.width / 2, corner.y + size.height * FROM)

        is Origin.Tapped -> minOf(origin.place.width / folder.width, origin.place.height / folder.height) to origin.place.center

        Origin.Gone -> {
            alpha *= motion.place.value
            return
        }
    }
    val middle = folder.center - corner
    val scale = lerp(1f, smallest, away)
    scaleX = scale
    scaleY = scale
    transformOrigin = TransformOrigin(middle.x / size.width, middle.y / size.height)
    val way = start - folder.center
    translationX = way.x * away
    translationY = way.y * away
}

/** Lays out the folder, and the paper above it. On a phone held sideways the paper comes out at the side. */
@Composable
private fun Desk(
    motion: FolderMotion,
    origin: Origin,
    back: @Composable () -> Unit,
    paper: @Composable () -> Unit,
    front: @Composable () -> Unit,
) {
    // The folder's front as it is laid out, and where this layout is on the screen.
    var folderPlace by remember { mutableStateOf(IntRect.Zero) }
    var corner by remember { mutableStateOf(Offset.Zero) }
    // How much of the paper reaches below the folder and must not be seen there.
    var below by remember { mutableIntStateOf(0) }
    Layout(
        listOf(
            back,
            {
                val hidden = Modifier.graphicsLayer { alpha = if (below < 0) motion.risen.value else 1f }
                    .drawWithContent { clipRect(bottom = size.height - below.coerceAtLeast(0)) { this@drawWithContent.drawContent() } }
                Box(hidden, propagateMinConstraints = true) { paper() }
            },
            front,
        ),
        Modifier.fillMaxSize().onPlaced { corner = it.positionInRoot() }.graphicsLayer {
            comesFrom(origin, folderPlace.toRect().translate(corner), corner, motion)
        },
    ) { (backs, papers, fronts), space ->
        val sideways = space.maxWidth > space.maxHeight && space.maxHeight < 560.dp.roundToPx()
        val (width, height) = space.maxWidth to space.maxHeight
        val (bar, edge, inset) = listOf(56.dp.roundToPx(), 20.dp.roundToPx(), 12.dp.roundToPx())
        val folderWidth = if (sideways) minOf((width - bar) / 2 - edge, 340.dp.roundToPx()) else minOf(width - 2 * edge, 400.dp.roundToPx())
        val folder = fronts.first().measure(Constraints(folderWidth, folderWidth, 0, height - (if (sideways) inset else bar)))
        val cover = backs.first().measure(Constraints.fixedWidth(folderWidth))
        val x = if (sideways) bar else (width - folderWidth) / 2
        val lowest = if (sideways) (height - folder.height) / 2 else height - folder.height - edge
        val highest = if (sideways) lowest else (height - folder.height) / 2
        // The paper goes a little way into the folder.
        val inside = FolderTab.roundToPx() + 26.dp.roundToPx()
        val sheetWidth = if (sideways) minOf(width - x - folderWidth - 2 * edge, 420.dp.roundToPx()) else folderWidth - 2 * inset
        val room = if (sideways) height - 2 * inset else lowest + inside - bar
        val sheet = papers.first().measure(
            Constraints(sheetWidth, sheetWidth, room.coerceIn(inside, 430.dp.roundToPx()), room.coerceIn(inside, 520.dp.roundToPx())),
        )
        layout(width, height) {
            val risen = motion.risen.value
            val y = lerp(highest, lowest, risen)
            cover.placeRelative(x, y)
            if (sideways) {
                below = -1
                sheet.placeRelative(lerp(x, x + folderWidth + edge, risen), (height - sheet.height) / 2)
            } else {
                val top = lerp(y - 22.dp.roundToPx(), y + inside - sheet.height, risen)
                below = (top + sheet.height - (y + folder.height - inset)).coerceAtLeast(0)
                sheet.placeRelative(x + inset, top)
            }
            folder.placeRelative(x, y)
            // Laid out from the right in right-to-left scripts, as placeRelative does.
            val left = if (layoutDirection == LayoutDirection.Rtl) width - x - folder.width else x
            folderPlace = IntRect(IntOffset(left, y), IntSize(folder.width, folder.height))
        }
    }
}
