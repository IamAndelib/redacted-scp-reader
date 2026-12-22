package app.redacted.reader.reader

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember

/** Where the folder is on its way. Each goes from 0 to 1. */
internal class FolderMotion(
    /** From where it was tapped, or the query field, to its place. */
    val place: State<Float>,
    /** How far the summary is out of the folder. */
    val risen: State<Float>,
    /** The folder fades while it goes away, but not while it comes. */
    val seen: State<Float>,
    /** How dark the page below is. */
    val dark: State<Float>,
)

private const val COME = 370
private const val RISE = 400
private const val SINK = 300
private const val GO = 400
internal const val GROW = 320
internal val Arrive = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val Leave = CubicBezierEasing(0.4f, 0f, 0.5f, 1f)
private val Fade = CubicBezierEasing(0.35f, 0f, 0.75f, 1f)

/**
 * Opening a file: the folder comes up, and when it is in its place and the page is there, the summary rises out of it.
 * Going back runs the same backwards. [shown] is the screen's own coming and going, so a finger can pull it too.
 */
@Composable
internal fun rememberFolderMotion(shown: Transition<EnterExitState>, ready: Boolean): FolderMotion {
    // A back swipe that is let go of leaves the screen on its way back from gone, with the folder already in its place.
    val there = shown.currentState == EnterExitState.Visible ||
        (shown.currentState == EnterExitState.PostExit && shown.targetState == EnterExitState.Visible)
    val rise by animateFloatAsState(if (ready && there) 1f else 0f, tween(RISE, easing = Arrive), label = "rise")

    @Composable
    fun part(come: FiniteAnimationSpec<Float>, go: (wait: Int) -> FiniteAnimationSpec<Float>) = shown.animateFloat(
        { if (targetState == EnterExitState.PostExit) go(if (rise > 0f) SINK else 0) else come },
        label = "folder",
    ) { if (it == EnterExitState.Visible) 1f else 0f }

    val place = part(tween(COME, easing = Arrive)) { tween(GO, it, Leave) }
    val seen = part(snap()) { tween(GO, it, Fade) }
    val dark = part(tween(COME, easing = Arrive)) { tween(GO, it, Fade) }
    val sheet = part(snap()) { tween(SINK, easing = Leave) }
    val risen = remember(sheet) { derivedStateOf { rise * sheet.value } }
    return FolderMotion(place, risen, seen, dark)
}
