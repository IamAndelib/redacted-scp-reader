package app.redacted.reader.reader

import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.sp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class BarsTest : ScreenTest() {
    @Test
    fun `a black bar is one piece at every text size`() {
        val sizes = listOf(12, 13, 16, 17, 18, 21, 24)
        screen.setContent {
            RedactedTheme {
                Surface {
                    androidx.compose.foundation.layout.Column {
                        sizes.forEach { SpanText(words("█".repeat(12)), actions(), Modifier.testTag("bar-$it"), BookText.copy(fontSize = it.sp)) }
                    }
                }
            }
        }
        sizes.forEach { size ->
            val drawn = screen.onNodeWithTag("bar-$size").captureToImage().asAndroidBitmap()
            val ink = drawn.getPixel(4, drawn.height / 2)
            val row = (4 until drawn.width - 4).map { drawn.getPixel(it, drawn.height / 2) }
            assertEquals("gaps in a bar of $size sp ${row.take(60).map { Integer.toHexString(it) }.distinct()}", 0, row.dropLastWhile { it != ink }.count { it != ink })
        }
    }
}
