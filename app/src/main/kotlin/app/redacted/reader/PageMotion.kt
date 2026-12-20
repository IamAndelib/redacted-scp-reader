package app.redacted.reader

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.unveilIn
import androidx.compose.animation.veilOut
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavBackStackEntry

private typealias Pages = AnimatedContentTransitionScope<NavBackStackEntry>

/**
 * Opening a file lays it over the page below like a sheet of paper, and going back pulls it off again. The sheet comes
 * from the end of the line and always leaves there. It keeps its size and is never see-through, so two texts don't mix.
 * The page below moves a little and lies in its shadow.
 */
internal object PageMotion {
    /** Many phones halve this, and the first pictures are often late because the page below has to be built. */
    const val MILLIS = 420
    private const val TAB_MILLIS = 140

    /** The page below moves this much less than the sheet. */
    private const val DEPTH = 4
    private val Shadow = Color.Black.copy(alpha = 0.32f)
    val Settle = CubicBezierEasing(0.4f, 0f, 0.4f, 1f)

    val open: Pages.() -> EnterTransition = { slideIntoContainer(SlideDirection.Start, time(Settle)) }
    val cover: Pages.() -> ExitTransition = {
        slideOutOfContainer(SlideDirection.Start, time(Settle)) { it / DEPTH } + veilOut(time(Settle), Shadow)
    }
    val uncover: Pages.() -> EnterTransition = { uncover(Settle) }
    val close: Pages.() -> ExitTransition = { slideOutOfContainer(SlideDirection.End, time(Settle)) }

    // While a finger pulls, the sheet moves evenly with it.
    val uncoverByHand: Pages.(Int) -> EnterTransition = { uncover(LinearEasing) }
    val closeByHand: Pages.(Int) -> ExitTransition = { slideOutOfContainer(SlideDirection.End, time(LinearEasing)) }

    /** Tabs lie next to each other, so they only change over quickly. */
    val showTab: Pages.() -> EnterTransition = { fadeIn(tween(TAB_MILLIS)) }
    val hideTab: Pages.() -> ExitTransition = { fadeOut(tween(TAB_MILLIS)) }

    private fun <T> time(easing: Easing) = tween<T>(MILLIS, easing = easing)

    private fun Pages.uncover(easing: Easing) =
        slideIntoContainer(SlideDirection.End, time(easing)) { it / DEPTH } + unveilIn(time(easing), Shadow)
}
