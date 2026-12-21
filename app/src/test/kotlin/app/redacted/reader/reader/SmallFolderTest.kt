package app.redacted.reader.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.Folder
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.ObjectClass
import org.junit.Assert.assertTrue
import org.junit.Test

class SmallFolderTest : ScreenTest() {
    @Test
    fun `the number on a small folder stands clear of its bottom edge`() {
        val numbers = listOf("9503", "173", "8888", "001")
        screen.setContent { RedactedTheme { Column { numbers.forEach { Box(Modifier.testTag(it)) { Folder(it, ObjectClass.KETER) } } } } }
        numbers.forEach { number -> spaceUnder(number) }
    }

    private fun spaceUnder(number: String) {
        val image = screen.onNodeWithTag(number).captureToImage().asAndroidBitmap()
        val density = screen.density.density
        // The class mark sits at the top left and the round corners show what is behind; the number is the only ink in
        // the middle of the folder's lower half.
        val middle = (12 * density).toInt() until image.width - (12 * density).toInt()
        val lowestInk = (image.height - 1 downTo image.height / 2).first { y ->
            middle.any { x -> Color(image.getPixel(x, y)).let { it.alpha > 0.9f && it.luminance() < 0.08f } }
        }
        val gap = (image.height - 1 - lowestInk) / density
        assertTrue("$number: ${"%.1f".format(gap)} dp under the number", gap >= 5f)
    }
}
