package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.LogLine
import app.redacted.reader.model.TableCell
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.abs

/** A card inside a fold stands out from the fold, as it does from the page. */
class CardGroundTest : ScreenTest() {
    private val cells = listOf("Lamp", "Door").map { TableCell(listOf(text(it))) }
    private val cards = mapOf(
        "sound" to Block.Sound("https://sounds.example.org/hum.mp3", "/scp-0000/html/1"),
        "video" to Block.Video(Block.Video.YOUTUBE, "abcDEF12_-x"),
        "withheld part" to Block.Unsupported("iframe"),
        "code" to Block.Code("lamp = on"),
        "log" to Block.Log("Interview", lines = listOf(LogLine.Said("Dr. Vale", words("It hums.")))),
        "table" to Block.Table(listOf(cells, cells)),
    )

    private fun apart(a: Int, b: Int) = listOf(16, 8, 0).maxOf { abs((a shr it and 255) - (b shr it and 255)) }

    @Test
    fun `every card shows on the page and in a fold, light and dark`() {
        var look by mutableStateOf(Triple(cards.keys.first(), true, false))
        var under = 0
        screen.setContent {
            val (name, dark, inFold) = look
            RedactedTheme(dark = dark) {
                val ground = if (inFold) foldGround(FoldKind.PLAIN) else MaterialTheme.colorScheme.background
                under = ground.toArgb()
                CompositionLocalProvider(LocalGround provides if (inFold) ground else LocalGround.current) {
                    Column(Modifier.testTag("fold").width(360.dp).background(ground)) { key(look) { BlockView(cards.getValue(name), actions()) } }
                }
            }
        }
        val flush = cards.keys.flatMap { name -> listOf(true, false).flatMap { dark -> listOf(true, false).map { Triple(name, dark, it) } } }.filter {
            screen.runOnIdle { look = it }
            val picture = screen.onNodeWithTag("fold").captureToImage().asAndroidBitmap()
            apart(picture.getPixel(8, picture.height / 2), under) < 9
        }
        assertEquals(emptyList<Any>(), flush)
    }
}
