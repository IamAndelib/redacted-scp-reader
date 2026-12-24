package app.redacted.reader.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

private val NightAmber = Color(0xFFFF8A1F)

/** What a page is multiplied with to warm it for the night: it takes the blue out, more of it the higher [part] is, 0 to 1. */
fun nightWarmth(part: Float): Color = lerp(Color.White, NightAmber, part)

/** What darkens a page below the phone's own brightness. */
val NightBlack = Color(0xFF000000)
