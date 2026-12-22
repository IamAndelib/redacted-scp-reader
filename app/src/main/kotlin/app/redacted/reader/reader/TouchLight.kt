package app.redacted.reader.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch

/** How long a link stays lit after a tap. In a list a quick tap is known only as the finger lifts, so it needs a while of its own. */
private const val LIT_MILLIS = 120
private const val FADE_MILLIS = 250

/** 1 while touched, and back to 0 a moment after. */
@Composable
internal fun InteractionSource.light(): Float {
    val light = remember(this) { Animatable(0f) }
    LaunchedEffect(this) {
        interactions.filterIsInstance<PressInteraction>().collectLatest {
            if (it is PressInteraction.Press) {
                light.snapTo(1f)
            } else if (light.value >
                0f
            ) {
                light.animateTo(0f, tween(FADE_MILLIS, LIT_MILLIS))
            }
        }
    }
    return light.value
}

/** Which link of a text was tapped just now, counted from 0. */
@Stable
internal class TappedLink(private val scope: CoroutineScope) {
    var number by mutableStateOf<Int?>(null)
        private set
    private var fading: Job? = null

    fun tap(link: Int) {
        fading?.cancel()
        number = link
        fading = scope.launch {
            val start = withFrameMillis { it }
            while (withFrameMillis { it } - start < LIT_MILLIS + FADE_MILLIS) Unit
            number = null
        }
    }
}

@Composable
internal fun rememberTappedLink(): TappedLink {
    val scope = rememberCoroutineScope()
    return remember { TappedLink(scope) }
}
