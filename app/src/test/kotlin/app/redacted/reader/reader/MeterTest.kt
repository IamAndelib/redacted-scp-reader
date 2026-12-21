package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.heat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MeterTest : ScreenTest() {
    @Test
    fun `a meter's squares take the heat of the ladder's steps`() {
        screen.setContent { Box(Modifier.background(Color.Black).testTag("meter")) { Meter(3, Color.White, square = 20.dp) } }
        val image = screen.onNodeWithTag("meter").captureToImage().asAndroidBitmap()
        val step = image.width / 5
        val middle = { square: Int -> image.getPixel(square * step + step / 2, image.height / 2) }
        (1..3).forEach { assertEquals("square $it", heat(it).toArgb(), middle(it - 1)) }
        (4..5).forEach { assertNotEquals("square $it", heat(it).toArgb(), middle(it - 1)) }
    }
}
