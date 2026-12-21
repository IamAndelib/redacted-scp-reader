package app.redacted.reader.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** A tab that isn't chosen: a sheet of the same stuff as the panel, darker, lying behind it. */
fun tabBehind(panel: Color): Color = lerp(panel, Color.Black, if (panel.luminance() < 0.3f) 0.4f else 0.1f)

/** Every other row of a long table: a little lighter on a dark page, a little darker on a light one. */
fun rowShade(ground: Color): Color = lerp(ground, if (ground.luminance() < 0.3f) Color.White else Color.Black, 0.05f)
