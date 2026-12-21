package app.redacted.reader.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

/**
 * Heat, one ramp for disruption and risk alike: pale straw to deep crimson, like metal heating up. No green, so the lowest
 * step doesn't read as "safe"; it reads the same for people who can't tell red from green.
 */
private val Heat = listOf(Color(0xFFF3E3A0), Color(0xFFF2C14E), Color(0xFFF0903C), Color(0xFFE0533F), Color(0xFFB3243A))

/** Dark words on the pale steps, white on the deep ones. */
private val DarkInk = Color(0xFF17191C)

/** The color of [step], 1 to 5. */
fun heat(step: Int): Color = Heat[step.coerceIn(1, Heat.size) - 1]

/** Words that can be read on [heat] of [step]. */
fun onHeat(step: Int): Color = listOf(DarkInk, Color.White).maxBy { contrast(it, heat(step)) }

/** How a step of a ladder is lit when the file is at step [at]: its own step full, those below half, those above dark. */
enum class Rung { FULL, HALF, DARK }

fun rung(step: Int, at: Int): Rung = when {
    step == at -> Rung.FULL
    step < at -> Rung.HALF
    else -> Rung.DARK
}

/** The background of [step] and the words on it, on a sheet in [colors] (its `surfaceContainerHigh`). */
fun rungColors(step: Int, at: Int, colors: ColorScheme): Pair<Color, Color> = when (rung(step, at)) {
    Rung.FULL -> heat(step) to onHeat(step)

    Rung.HALF -> heat(step).copy(alpha = 0.22f).let { half ->
        val shown = half.compositeOver(colors.surfaceContainerHigh)
        half to listOf(colors.onSurface, DarkInk, Color.White).maxBy { contrast(it, shown) }
    }

    Rung.DARK -> colors.onSurface.copy(alpha = 0.06f) to colors.onSurfaceVariant
}
