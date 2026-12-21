package app.redacted.reader.reader

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Transition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FolderBack
import app.redacted.reader.designsystem.FolderButton
import app.redacted.reader.designsystem.FolderFront
import app.redacted.reader.designsystem.FolderTab
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.OnClassColor
import app.redacted.reader.designsystem.StampInk
import app.redacted.reader.model.fileName
import app.redacted.reader.model.fileNumber
import app.redacted.reader.model.minutes

/** As small as the folder is where it comes from, and how far down on the screen that is: the query field. */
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
    onPaper: (Rect) -> Unit = {},
) {
    val article = (state as? ReaderState.Shown)?.article
    val classLabel = article?.classes?.firstOrNull()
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
                back = { FolderBack(classLabel?.main) },
                paper = { if (article != null) Summary(article, Modifier.onGloballyPositioned { onPaper(it.boundsInRoot()) }) },
                front = {
                    FolderFront(
                        fileNumber(slug) ?: article?.title ?: fileName(slug),
                        classLabel?.let { className(it) } ?: stringResource(R.string.file),
                        classLabel?.main,
                    ) {
                        if (article != null) {
                            FolderButton(onRead) { Text(stringResource(R.string.read, minutes(article.blocks))) }
                        } else if (state is ReaderState.Problem) {
                            Problem(state.kind, onRetry)
                        } else {
                            // A slow file: the folder says it is on its way, in the folder's own ink.
                            Declassifying(Modifier.fillMaxWidth(), ink = OnClassColor, words = OnClassColor)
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

@Composable
private fun Problem(kind: ProblemKind, onRetry: () -> Unit) {
    Stamp(stringResource(kind.stamp), StampInk)
    Text(stringResource(kind.message), color = OnClassColor)
    // The way back is the arrow at the top; a button only where there is something to retry.
    if (kind != ProblemKind.NOT_FOUND) FolderButton(onRetry) { Text(stringResource(R.string.try_again)) }
}

/** Lays out the folder, and the paper above it. On a phone held sideways the paper comes out at the side. */
@Composable
private fun Desk(motion: FolderMotion, back: @Composable () -> Unit, paper: @Composable () -> Unit, front: @Composable () -> Unit) {
    var middle by remember { mutableIntStateOf(0) }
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
        Modifier.fillMaxSize().graphicsLayer {
            val scale = lerp(SMALLEST, 1f, motion.place.value)
            scaleX = scale
            scaleY = scale
            alpha = motion.seen.value
            transformOrigin = TransformOrigin(0.5f, middle / size.height)
            translationY = (size.height * FROM - middle) * (1 - motion.place.value)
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
            middle = y + folder.height / 2
        }
    }
}
