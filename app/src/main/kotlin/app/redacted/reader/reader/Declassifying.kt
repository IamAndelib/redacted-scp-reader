package app.redacted.reader.reader

import android.animation.ValueAnimator
import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.TextSize
import kotlinx.coroutines.delay

/** A wait shorter than this shows nothing: a flash of a loader reads as a flicker. */
internal const val QUIET_MS = 300L

/** How long one line takes to lift and settle again. */
private const val LIFT_MS = 1200

/** The lines under the bars, as parts of the width: uneven, like text. */
private val LiftingLines = listOf(0.8f, 0.62f, 0.9f, 0.45f)

/**
 * The one look of every wait (a file, the original, a picture, a recording): black bars lift off lines of text in turn,
 * over DECLASSIFYING…. It comes only after [QUIET_MS], unless that was [waited] already; with the phone's animations off ([still]) it stands still. On the
 * black of a viewer, whatever the theme, it takes the viewer's [ink] and [words].
 */
@Composable
internal fun Declassifying(
    modifier: Modifier = Modifier,
    still: Boolean = !ValueAnimator.areAnimatorsEnabled(),
    ink: Color = MaterialTheme.colorScheme.onSurface,
    words: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    waited: Boolean = false,
) {
    var due by remember { mutableStateOf(waited) }
    LaunchedEffect(Unit) {
        delay(QUIET_MS)
        due = true
    }
    val label = stringResource(R.string.loading)
    Box(modifier.semantics(mergeDescendants = true) { if (due) contentDescription = label }, Alignment.Center) {
        if (!due) return@Box
        val lift = if (still) null else rememberInfiniteTransition("lift")
        Column(Modifier.widthIn(max = 220.dp).fillMaxWidth(0.6f).padding(16.dp), Arrangement.spacedBy(9.dp), Alignment.Start) {
            LiftingLines.forEachIndexed { i, width ->
                Box(Modifier.fillMaxWidth(width).height(10.dp).alpha(lift.lifted(i)).background(ink))
            }
            Text(
                stringResource(R.string.declassifying),
                // One word, whole: at a large text size it runs past the bars rather than breaking or losing its dots.
                Modifier.padding(top = 6.dp).wrapContentWidth(Alignment.Start, unbounded = true),
                color = words,
                fontFamily = FactFont,
                fontSize = TextSize.FINE,
                letterSpacing = 1.3.sp,
                maxLines = 1,
            )
        }
    }
}

/** How far line [i] has lifted: its bar's opacity, in turn with the others; fully there when the loader stands still. */
@Composable
private fun InfiniteTransition?.lifted(i: Int): Float = this?.animateFloat(
    1f,
    0.3f,
    infiniteRepeatable(tween(LIFT_MS, easing = LinearEasing), RepeatMode.Reverse, StartOffset(i * LIFT_MS / LiftingLines.size)),
    "line $i",
)?.value ?: 1f

/** The loader in one line, for a wait inside a small control (a sound being prepared): the same bars, side by side. */
@Composable
internal fun LiftingBars(modifier: Modifier = Modifier, still: Boolean = !ValueAnimator.areAnimatorsEnabled()) {
    val label = stringResource(R.string.loading)
    val ink = MaterialTheme.colorScheme.onSurface
    val lift = if (still) null else rememberInfiniteTransition("lift")
    Row(modifier.semantics { contentDescription = label }, Arrangement.spacedBy(4.dp)) {
        LiftingLines.indices.forEach { i -> Box(Modifier.width(26.dp).height(5.dp).alpha(lift.lifted(i)).background(ink)) }
    }
}
