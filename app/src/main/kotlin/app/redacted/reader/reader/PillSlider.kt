package app.redacted.reader.reader

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.designsystem.TextSize
import kotlin.math.roundToInt

/**
 * A value from a [range] that is slid: its [name] and number, and below them a line with a pill on it that grows a little
 * while it is held. [onTry] gets every value on the way, [onDone] is called when the finger lets go.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PillSlider(
    name: String,
    value: Int,
    range: IntRange,
    onTry: (Int) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val dragged by touches.collectIsDraggedAsState()
    val held = pressed || dragged
    val at = remember(range) { SliderState(value.toFloat(), trackRange = range.first.toFloat()..range.last.toFloat()) }
    // Changed by something else, such as Reset; under the finger the pill follows the finger.
    SideEffect { if (!held && at.value != value.toFloat()) at.value = value.toFloat() }
    val wide by animateDpAsState(if (held) 18.dp else 12.dp)
    val high by animateDpAsState(if (held) 38.dp else 28.dp)
    Column(modifier) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, Arrangement.SpaceBetween) {
            Text(name, fontSize = TextSize.PLAIN, lineHeight = 20.sp)
            Text("$value", fontSize = TextSize.PLAIN, lineHeight = 20.sp)
        }
        Slider(
            at,
            onValueChange = {
                at.value = it
                onTry(it.roundToInt())
            },
            modifier = Modifier.height(48.dp).semantics {
                contentDescription = name
                stateDescription = "$value"
            },
            onValueChangeFinished = onDone,
            interactionSource = touches,
            thumb = {
                // Always as wide as the held pill, so that nothing shifts when it grows.
                Box(Modifier.size(18.dp, 38.dp), Alignment.Center) {
                    Box(Modifier.size(wide, high).background(colors.primary, CircleShape))
                }
            },
            track = { state ->
                val full = colors.primary
                val rest = colors.outline.copy(alpha = 0.4f)
                Box(
                    Modifier.fillMaxWidth().height(6.dp).drawBehind {
                        val pill = state.coercedValueAsFraction * size.width
                        // The line reaches as far as the pill does at both ends; a little ground shows beside the pill.
                        val beyond = 9.dp.toPx()
                        val gap = 13.dp.toPx()
                        val round = CornerRadius(size.height / 2)
                        // The pill starts at the right where the phone reads from there.
                        scale(if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, 1f) {
                            fun line(color: Color, start: Float, end: Float) {
                                if (end > start) drawRoundRect(color, Offset(start, 0f), Size(end - start, size.height), round)
                            }
                            line(full, -beyond, pill - gap)
                            line(rest, pill + gap, size.width + beyond)
                        }
                    },
                )
            },
        )
    }
}
