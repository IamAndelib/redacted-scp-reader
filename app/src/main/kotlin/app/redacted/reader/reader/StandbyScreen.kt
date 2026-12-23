package app.redacted.reader.reader

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.afterTouch
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.HazardYellow
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TerminalBright
import app.redacted.reader.designsystem.TerminalGround
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.designsystem.ViewerGround

private const val BREATH_MS = 1800
private const val ROLL_MS = 6000
private const val WAKE_MS = 260

/** How much of the glass the light rolling down it covers. */
private const val BAND = 0.34f

/** An old tube screen on standby, its power button aglow; a touch anywhere on it wakes it. With the phone's animations off it is [still]. */
@Composable
internal fun StandbyScreen(onActivate: () -> Unit, still: Boolean = !ValueAnimator.areAnimatorsEnabled()) {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val light = if (still) null else rememberInfiniteTransition("standby")
    val breath = light?.animateFloat(0.25f, 1f, infiniteRepeatable(tween(BREATH_MS), RepeatMode.Reverse), "breath")
    val roll = light?.animateFloat(-BAND, 1f, infiniteRepeatable(tween(ROLL_MS, easing = LinearEasing)), "roll")
    Box(
        Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(ViewerGround)
            .clickable(
                touches,
                ripple(color = TerminalBright),
                onClickLabel = stringResource(R.string.activate),
                role = Role.Button,
                onClick = afterTouch(onActivate),
            )
            .padding(7.dp).clip(Rounding.Tube).border(1.dp, HazardYellow.copy(alpha = 0.2f), Rounding.Tube).drawBehind {
                tube(roll?.value)
            },
        Alignment.Center,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(64.dp).drawBehind { glow(breath?.value ?: 0.7f) }
                    .background(if (pressed) HazardYellow else HazardYellow.copy(alpha = 0.09f), CircleShape)
                    .border(2.dp, HazardYellow.copy(alpha = 0.85f), CircleShape),
                Alignment.Center,
            ) {
                Glyph(Glyphs.POWER, null, size = 30.dp, color = if (pressed) TerminalGround else TerminalBright)
            }
            Text(
                stringResource(R.string.live_standby),
                style = TextStyle(
                    TerminalBright,
                    TextSize.PLAIN,
                    FontWeight.Medium,
                    fontFamily = FactFont,
                    letterSpacing = 1.6.sp,
                    shadow = Shadow(HazardYellow.copy(alpha = 0.45f), blurRadius = 12f),
                ),
            )
        }
    }
}

/** The dark glass: a little light in its middle, a band of it [rolling] down, as far as it is, and the tube's lines across. */
private fun DrawScope.tube(rolling: Float?) {
    drawRect(
        Brush.radialGradient(
            0f to HazardYellow.copy(alpha = 0.15f),
            0.62f to HazardYellow.copy(alpha = 0.05f),
            1f to Color.Transparent,
            radius = (size.width * 0.62f).coerceAtLeast(1f),
        ),
    )
    if (rolling != null) {
        val top = rolling * size.height
        val high = BAND * size.height
        val band = Brush.verticalGradient(
            0f to Color.Transparent,
            0.6f to HazardYellow.copy(alpha = 0.05f),
            1f to Color.Transparent,
            startY = top,
            endY = top + high,
        )
        drawRect(band, Offset(0f, top), Size(size.width, high))
    }
    val line = 1.dp.toPx()
    var y = 0f
    while (y < size.height) {
        drawRect(ViewerGround.copy(alpha = 0.5f), Offset(0f, y), Size(size.width, line))
        y += 3 * line
    }
}

/** The light round the button: a steady ring close to it, and a wider one as [strong] as the breath is. */
private fun DrawScope.glow(strong: Float) {
    ring(8.dp.toPx(), 0.3f)
    ring(24.dp.toPx(), 0.32f * strong)
}

/** Light that fades within [reach] of the button's edge; none on the button itself. */
private fun DrawScope.ring(reach: Float, alpha: Float) {
    val edge = size.minDimension / 2
    val all = edge + reach
    drawCircle(
        Brush.radialGradient(
            edge / all to Color.Transparent,
            edge / all to HazardYellow.copy(alpha = alpha),
            1f to Color.Transparent,
            radius = all,
        ),
        radius = all,
    )
}

/** What the tube shows once it wakes: it opens from a bright line, once, and not again when the phone is turned. */
@Composable
internal fun Waking(content: @Composable () -> Unit) {
    var awake by rememberSaveable { mutableStateOf(!ValueAnimator.areAnimatorsEnabled()) }
    val open = remember { Animatable(if (awake) 1f else 0.012f) }
    LaunchedEffect(Unit) {
        awake = true
        open.animateTo(1f, tween(WAKE_MS, delayMillis = WAKE_MS))
    }
    Box(Modifier.fillMaxWidth().background(ViewerGround), Alignment.Center) {
        Box(Modifier.graphicsLayer { scaleY = open.value }) { content() }
        if (open.value <
            1f
        ) {
            Box(
                Modifier.matchParentSize().graphicsLayer {
                    scaleY = open.value
                }.background(TerminalBright.copy(alpha = 1f - open.value)),
            )
        }
    }
}
