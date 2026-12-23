package app.redacted.reader.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp

/** The six sizes of the app's words; none is written out anywhere else, except what is drawn on a folder. */
object TextSize {
    /** Labels, facts and other small print. */
    val FINE = 12.sp

    /** What the interface says, and the titles of cards. */
    val PLAIN = 14.sp

    /** The name of a file, a choice or a value. */
    val NAME = 16.sp

    /** The story, and what is as important. */
    val STORY = 18.sp

    /** The heading of a screen or a sheet. */
    val HEADING = 22.sp

    /** One thing that stands out alone, such as a paper's masthead. */
    val DISPLAY = 30.sp
}

/** Whether the reader's text is so large that what stands side by side has to go below each other. */
@Composable
@ReadOnlyComposable
fun isLargeText(): Boolean = LocalDensity.current.fontScale > 1.3f
