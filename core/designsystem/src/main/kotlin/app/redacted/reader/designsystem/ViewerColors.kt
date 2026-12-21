package app.redacted.reader.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/** The black every viewer stands on (the full-screen picture, the viewing room, a video's page), whatever the theme. */
val ViewerGround = Color.Black

/** Marks and words at full strength on [ViewerGround], and over a picture. */
val ViewerInk = Color.White

/** The dimming behind a sheet, and under a page that slides over another. */
val Scrim = Color.Black.copy(alpha = 0.32f)

/** The paper a withheld part without a ground of its own is set on, alone in the reading room. */
val ReadingRoomPaper = Color.White

/** The color as CSS writes it, for the pages the app gives a look of its own. */
fun Color.css(): String = "#%06X".format(toArgb() and 0xFFFFFF)

/** Words on the black of the full-screen picture, whatever the reader's theme: the caption, and the quieter credit. */
val ViewerWords = Color(0xFFE6E2DA)
val ViewerQuiet = Color(0xFF9AA3B2)

/** The dark room a withheld part is shown alone in, on the original (as the mock's dark bar). */
val ReadingRoomGround = Color(0xFF0B0F15)

/** The dot of a recording in progress, on the viewing room's picture. */
val RecordingRed = Color(0xFFE5484D)
