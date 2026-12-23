package app.redacted.reader.room

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.redacted.reader.R

/**
 * How far a recording is, with a handle to move through it: for videos and for sounds. [rest] is the color of what is
 * still to come, on the ground this lies on. A recording that doesn't tell its length can't be moved through.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeLine(deck: Deck, accent: Color, rest: Color, modifier: Modifier = Modifier, onTouch: () -> Unit = {}) {
    val said = stringResource(R.string.time_line)
    val colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = rest)
    val state = rememberSliderState()
    // The deck knows where the recording is, also while the handle is held.
    state.value = if (deck.length > 0) deck.position.toFloat() / deck.length else 0f
    Slider(
        state,
        onValueChange = {
            onTouch()
            deck.hold((it * deck.length).toLong())
        },
        modifier = modifier.semantics { contentDescription = said }.testTag("timeline"),
        enabled = deck.length > 0,
        onValueChangeFinished = deck::letGo,
        colors = colors,
        // The library ends the line in a dot that looks like something to touch.
        track = { SliderDefaults.Track(it, colors = colors, drawStopIndicator = null) },
    )
}
