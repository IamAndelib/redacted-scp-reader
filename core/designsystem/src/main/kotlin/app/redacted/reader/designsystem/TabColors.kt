package app.redacted.reader.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/**
 * Where a card lies, or a chosen tab and its panel: one step up from the [ground] they sit on, as the reading sheet's
 * panel is from its strip. Lighter on a dark ground, darker on a light one, so it shows on the page and in a fold alike.
 */
fun oneStepUp(ground: Color): Color = if (ground.luminance() < 0.3f) lerp(ground, Color.White, 0.07f) else lerp(ground, Color.Black, 0.05f)

/** The strip under a row of tabs: one step back from the [ground], the other way from the panel. */
fun tabStrip(ground: Color): Color = if (ground.luminance() < 0.3f) lerp(ground, Color.Black, 0.25f) else lerp(ground, Color.White, 0.6f)

/** A tab that isn't chosen: a sheet of the same stuff as the panel, darker, lying behind it. */
fun tabBehind(panel: Color): Color = lerp(panel, Color.Black, if (panel.luminance() < 0.3f) 0.4f else 0.1f)

/** A tab that isn't chosen, standing on a [strip]: on a dark one, halfway to the [panel], so it shows against both. */
fun tabBehind(panel: Color, strip: Color): Color = if (strip.luminance() < 0.3f) lerp(strip, panel, 0.5f) else tabBehind(panel)

/** Every other row of a long table: a little lighter on a dark page, a little darker on a light one. */
fun rowShade(ground: Color): Color = lerp(ground, if (ground.luminance() < 0.3f) Color.White else Color.Black, 0.05f)
