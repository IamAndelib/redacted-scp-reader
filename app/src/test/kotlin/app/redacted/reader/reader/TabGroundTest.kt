package app.redacted.reader.reader

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.Tab
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** The chosen tab and its panel are one step from whatever they sit on, as in the reading sheet; the strip under the tabs is apart too. */
class TabGroundTest : ScreenTest() {
    private val tabs = Block.Tabs(listOf(Tab("Files", listOf(text("First list."))), Tab("Tales", listOf(text("Second list.")))))

    private fun apart(a: Int, b: Int) = listOf(16, 8, 0).maxOf { abs((a shr it and 255) - (b shr it and 255)) }

    private fun look(dark: Boolean, inFold: Boolean) {
        val block = if (inFold) Block.Collapsible("+ More by them", "- Less", listOf(tabs)) else tabs
        screen.setContent {
            RedactedTheme(dark = dark) {
                Column(Modifier.width(360.dp).background(MaterialTheme.colorScheme.background)) { BlockView(block, actions()) }
            }
        }
        if (inFold) screen.onNodeWithText("More by them").performClick()
        val picture: Bitmap = screen.onRoot().captureToImage().asAndroidBitmap()
        val chosen = screen.onAllNodesWithTag(FILE_TAB, useUnmergedTree = true)[0].fetchSemanticsNode().boundsInRoot
        val other = screen.onAllNodesWithTag(FILE_TAB, useUnmergedTree = true)[1].fetchSemanticsNode().boundsInRoot
        val words = screen.onNodeWithText("First list.").fetchSemanticsNode().boundsInRoot
        val ground = picture.getPixel(picture.width - 6, (chosen.top - 12).toInt().coerceAtLeast(1))
        val tab = picture.getPixel(chosen.left.toInt() + 4, chosen.center.y.toInt())
        val panel = picture.getPixel(words.left.toInt() - 4, words.center.y.toInt())
        val strip = picture.getPixel((other.right + 20).toInt(), other.center.y.toInt())
        val behind = picture.getPixel(other.left.toInt() + 4, other.center.y.toInt())
        val where = "dark=$dark inFold=$inFold: ground ${hex(
            ground,
        )}, panel ${hex(panel)}, tab ${hex(tab)}, strip ${hex(strip)}, other tab ${hex(behind)}"
        assertTrue(where, apart(panel, ground) >= 9)
        assertTrue(where, apart(tab, panel) <= 2)
        assertTrue(where, apart(strip, ground) >= 6)
        assertTrue(where, apart(strip, panel) >= 9)
        // A tab not chosen shows as a tab: apart from the strip it stands on and from the panel.
        assertTrue(where, apart(behind, strip) >= 6)
        assertTrue(where, apart(behind, panel) >= 6)
    }

    private fun hex(color: Int) = Integer.toHexString(color)

    /** Tabs inside a tab sit on its panel: theirs is one step up again, not the same color. */
    private fun nested(dark: Boolean) {
        val outer = Block.Tabs(listOf(Tab("Outer", listOf(tabs)), Tab("Other", listOf(text("Elsewhere.")))))
        screen.setContent {
            RedactedTheme(dark = dark) {
                Column(Modifier.width(360.dp).background(MaterialTheme.colorScheme.background)) { BlockView(outer, actions()) }
            }
        }
        val picture: Bitmap = screen.onRoot().captureToImage().asAndroidBitmap()
        val words = screen.onNodeWithText("First list.").fetchSemanticsNode().boundsInRoot
        val outerPanel = picture.getPixel(4, words.center.y.toInt())
        val innerPanel = picture.getPixel(words.left.toInt() - 4, words.center.y.toInt())
        assertTrue("dark=$dark: outer ${hex(outerPanel)}, inner ${hex(innerPanel)}", apart(innerPanel, outerPanel) >= 9)
    }

    @Test
    fun `tabs inside a tab on a dark page`() = nested(dark = true)

    @Test
    fun `tabs inside a tab on a light page`() = nested(dark = false)

    @Test
    fun `in a fold on a dark page`() = look(dark = true, inFold = true)

    @Test
    fun `in a fold on a light page`() = look(dark = false, inFold = true)

    @Test
    fun `on a dark page`() = look(dark = true, inFold = false)

    @Test
    fun `on a light page`() = look(dark = false, inFold = false)
}
