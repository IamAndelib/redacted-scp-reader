package app.redacted.reader.reader

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.HazardBlack
import app.redacted.reader.designsystem.HazardYellow
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.Scheme
import app.redacted.reader.model.Span
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every action written as words looks and answers the same: one underlined style that lights up when touched. */
class TextActionTest : ScreenTest() {
    private fun actionsOnScreen() = screen.onAllNodesWithTag(TEXT_ACTION, useUnmergedTree = true).fetchSemanticsNodes()
        .map { node -> node.config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString(" ") }.sorted()

    @Test
    fun `the withheld card, the place bar and the end of a file all use the one text action`() {
        val taps = mutableListOf<String>()
        val article = Article("scp-0000", "SCP-0000", "https://scpwiki.com/scp-0000")
        screen.setContent {
            RedactedTheme {
                Column(androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    BlockView(Block.Unsupported("<div/>"), actions().copy(onOpenOriginal = { taps += "original" }))
                    PlaceBar("Description", 3) { taps += "outline" }
                    EndOfFile(article, { taps += "web" }, {}, {}, androidx.compose.ui.Modifier)
                }
            }
        }
        assertEquals(listOf("001", "Access original", "CC BY-SA 3.0", "Outline", "Site", "scpwiki.com/scp-0000"), actionsOnScreen())
        listOf("Access original", "Outline").forEach {
            screen.onNodeWithText(it).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        }
        screen.waitForIdle()
        assertEquals(listOf("original", "outline"), taps)
    }

    @Test
    fun `its words sit in line with the words around it, its touch area a finger high all the same`() {
        var taps = 0
        screen.setContent {
            RedactedTheme {
                Column {
                    Text("Above the link")
                    TextAction("Show the picture", { taps++ }, inLine = true)
                    Text("Below the link")
                }
            }
        }
        val above = screen.onNodeWithText("Above the link").fetchSemanticsNode().boundsInRoot
        val words = screen.onNodeWithTag(TEXT_ACTION, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val below = screen.onNodeWithText("Below the link").fetchSemanticsNode().boundsInRoot
        val gap = with(screen.density) { 4.dp.toPx() }
        assertTrue("$above, $words, $below", words.top - above.bottom <= gap && below.top - words.bottom <= gap)
        // Its words start where the words above start.
        assertEquals(above.left, words.left, 1f)
        val action = screen.onNodeWithText("Show the picture").assertHeightIsAtLeast(48.dp)
        // Near the top of its touch area, beside the words above, a tap still counts.
        action.performTouchInput { click(Offset(centerX, 2f)) }
        screen.waitForIdle()
        assertEquals(1, taps)
    }

    @Test
    fun `in a centred card the word itself is centred, its icon hangs beside it`() {
        screen.setContent {
            RedactedTheme {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    TextAction("Retry", {}, glyph = Glyphs.AGAIN, centred = true)
                }
            }
        }
        val words = screen.onNodeWithTag(TEXT_ACTION, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(screen.onRoot().fetchSemanticsNode().boundsInRoot.center.x, words.center.x, 1f)
    }

    @Test
    fun `a way on beside words is underlined words, not a filled button`() {
        val picture = picture("wide.jpg", server = "pictures.example.org")
        screen.setContent {
            RedactedTheme {
                WithPictures(MadeUpPictures(screen.activity)) {
                    Column {
                        Picture(picture, actions(), Modifier)
                        ReadingProblem(ProblemKind.OFFLINE) {}
                    }
                }
            }
        }
        assertEquals(listOf("Always show these", "Retry", "Show picture"), actionsOnScreen())
    }

    @Test
    fun `in line in a row that slides sideways, the words keep their width`() {
        screen.setContent {
            RedactedTheme { Row(Modifier.horizontalScroll(rememberScrollState())) { TextAction("Show all", {}, inLine = true) } }
        }
        val bounds = screen.onNodeWithText("Show all").getBoundsInRoot()
        assertTrue("$bounds", bounds.right - bounds.left > 40.dp)
    }

    @Test
    fun `a quick tap lights the words up, long enough to be seen, and then they are as before`() {
        screen.setContent { RedactedTheme { LazyColumn { item { TextAction("Show all", {}) } } } }
        fun color() = layoutOf(screen.onNodeWithTag(TEXT_ACTION, useUnmergedTree = true)).layoutInput.style.color
        val before = color()
        screen.mainClock.autoAdvance = false
        screen.onNodeWithTag(TEXT_ACTION, useUnmergedTree = true).performClick()
        screen.mainClock.advanceTimeBy(100)
        assertNotEquals(before, color())
        screen.mainClock.advanceTimeBy(800)
        assertEquals(before, color())
    }

    @Test
    fun `so does a link in the text, and only that one`() {
        val spans = listOf(Span.Link("/scp-002", listOf(Span.Text("one"))), Span.Text(" and "), Span.Link("/scp-003", listOf(Span.Text("two"))))
        screen.setContent { RedactedTheme { LazyColumn { item { SpanText(spans, actions()) } } } }
        fun colors() = layoutOf(screen.onNodeWithText("one and two")).layoutInput.text.getLinkAnnotations(0, 11).map { it.item.styles?.style?.color }
        val before = colors()
        screen.mainClock.autoAdvance = false
        screen.onNodeWithText("one and two").performTouchInput { click(Offset(5f, centerY)) }
        screen.mainClock.advanceTimeBy(100)
        assertNotEquals(before[0], colors()[0])
        assertEquals(before[1], colors()[1])
        screen.mainClock.advanceTimeBy(800)
        assertEquals(before, colors())
    }

    private fun layoutOf(node: SemanticsNodeInteraction): TextLayoutResult = mutableListOf<TextLayoutResult>().also { found ->
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(found)
    }.first()

    @Test
    fun `a link that leaves the screen while lit is not lit when it is back`() {
        val list = LazyListState()
        lateinit var scope: CoroutineScope
        screen.setContent {
            scope = rememberCoroutineScope()
            RedactedTheme {
                LazyColumn(Modifier.size(300.dp, 200.dp), list) {
                    items(40) { item ->
                        Column {
                            SpanText(listOf(Span.Link("/scp-$item", listOf(Span.Text("link $item")))), actions())
                            TextAction("action $item", {})
                        }
                    }
                }
            }
        }
        fun lit(item: Int): Pair<Any?, Any?> = layoutOf(screen.onNodeWithText("link $item")).layoutInput.text.getLinkAnnotations(0, 4)
            .single().item.styles?.style?.color to layoutOf(screen.onNodeWithText("action $item", useUnmergedTree = true)).layoutInput.style.color
        val before = lit(0)
        screen.mainClock.autoAdvance = false
        screen.onNodeWithText("link 0").performTouchInput { click(Offset(5f, centerY)) }
        screen.onNodeWithText("action 0").performClick()
        screen.mainClock.advanceTimeBy(64)
        screen.runOnUiThread { scope.launch { list.scrollToItem(20) } }
        screen.mainClock.advanceTimeBy(64)
        screen.runOnUiThread { scope.launch { list.scrollToItem(0) } }
        screen.mainClock.advanceTimeBy(1000)
        assertEquals(listOf(before, before), listOf(lit(0), lit(1)))
    }

    @Test
    fun `every kind of button shows its touch before it acts, since it may be gone after`() {
        var done = 0
        val act = {
            done++
            Unit
        }
        screen.setContent {
            RedactedTheme {
                Column {
                    TextAction("Log out", act)
                    MainButton("Log in", act)
                    TerminalKey("Override", act)
                    StandbyScreen(act, still = true)
                }
            }
        }
        screen.mainClock.autoAdvance = false
        listOf("Log out", "Log in", "Override", "STANDBY").forEachIndexed { before, button ->
            screen.onNodeWithText(button).performClick()
            screen.mainClock.advanceTimeBy(64)
            assertEquals("$button lights up first", before, done)
            screen.mainClock.advanceTimeBy(160)
            assertEquals(button, before + 1, done)
        }
    }

    @Test
    fun `a filled button and a key on the glass get lighter over their whole shape, for a quick tap too`() {
        screen.setContent {
            RedactedTheme {
                Column {
                    MainButton("Log in", {}, ground = HazardYellow, ink = HazardBlack)
                    MainButton("Access file", {})
                    TerminalKey("Enter") {}
                }
            }
        }
        listOf("Log in", "Access file", "Enter").forEach { button ->
            val node = screen.onNodeWithText(button)

            // Beside the words, inside the corners.
            fun ground() = node.captureToImage().asAndroidBitmap().let { it.getPixel(it.width / 2, 6) }
            screen.mainClock.autoAdvance = false
            val before = ground()
            node.performClick()
            screen.mainClock.advanceTimeBy(80)
            val touched = ground()
            val change = ColorUtils.calculateContrast(touched or OPAQUE, before or OPAQUE)
            assertTrue("$button changes by $change", change >= 1.1)
            assertTrue("$button gets lighter", ColorUtils.calculateLuminance(touched) > ColorUtils.calculateLuminance(before))
            screen.mainClock.advanceTimeBy(1000)
            assertEquals("$button is as it was", before, ground())
            screen.mainClock.autoAdvance = true
        }
    }

    @Test
    fun `a button that is nearly white gets darker, as lighter wouldn't show`() {
        screen.setContent { RedactedTheme(Scheme.BLACKOUT, dark = true) { MainButton("Access file", {}) } }
        val node = screen.onNodeWithText("Access file")
        fun ground() = node.captureToImage().asAndroidBitmap().let { it.getPixel(it.width / 2, 6) }
        screen.mainClock.autoAdvance = false
        val before = ground()
        node.performClick()
        screen.mainClock.advanceTimeBy(80)
        assertTrue(ColorUtils.calculateContrast(ground() or OPAQUE, before or OPAQUE) >= 1.1)
    }

    private companion object {
        const val OPAQUE = 0xFF000000.toInt()
    }
}
