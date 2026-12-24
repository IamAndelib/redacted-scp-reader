package app.redacted.reader.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** What is so bright that white on it can't be seen. */
private const val NEAR_WHITE = 0.75f

/** Lights up a touched button: white, or its light [ink]. Only a [ground] that is nearly white already turns darker. */
fun highlightOn(ground: Color, ink: Color): Color = if (ink.luminance() < 0.5f && ground.luminance() < NEAR_WHITE) Color.White else ink
