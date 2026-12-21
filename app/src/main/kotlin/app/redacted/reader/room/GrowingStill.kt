package app.redacted.reader.room

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

private val LocalShared = compositionLocalOf<SharedTransitionScope?> { null }
private val LocalRoute = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Lets a video's still pass from one screen to the next: around every screen the still can grow between. */
@Composable
fun GrowingStills(content: @Composable () -> Unit) = SharedTransitionLayout {
    CompositionLocalProvider(LocalShared provides this, content = content)
}

/** One screen ([route] is its coming and going) whose video stills may grow into or out of the next screen's. */
@Composable
fun StillRoute(route: AnimatedVisibilityScope, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalRoute provides route, content = content)

/** The modifier for the still of the video [id] from [site]: the card's and the room's are one, and grow into each other. */
@Composable
internal fun growingStill(site: String, id: String): Modifier {
    val shared = LocalShared.current ?: return Modifier
    val route = LocalRoute.current ?: return Modifier
    return with(shared) { Modifier.sharedBounds(rememberSharedContentState("still $site $id"), route) }
}
