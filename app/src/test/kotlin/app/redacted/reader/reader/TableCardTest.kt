package app.redacted.reader.reader

import android.content.pm.ActivityInfo
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Span
import app.redacted.reader.model.TableCell
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

class TableCardTest : ScreenTest() {
    private fun show(table: Block.Table) = screen.setContent {
        RedactedTheme { Column(Modifier.width(360.dp)) { BlockView(table, actions()) } }
    }

    private fun cell(text: String, header: Boolean = false) = TableCell(listOf(text(text)), header)

    private val wide = Block.Table(
        listOf(listOf(cell("Name", true)) + (1..8).map { cell("Column number $it", true) }) +
            (1..6).map { r -> listOf(cell("Lamp $r")) + (1..8).map { cell("A long cell, number $it") } },
    )

    @Test
    fun `a table whose words fit is shown whole, wrapping like a browser`() {
        val sentence = "The lamp hums quietly whenever someone stands near it in the dark"
        show(Block.Table(listOf((1..4).map { cell("$sentence $it") })))
        screen.onNodeWithText("Expand table", substring = true).assertDoesNotExist()
        val table = screen.onNodeWithTag("table").getBoundsInRoot()
        (1..4).forEach {
            val words = screen.onNodeWithText("$sentence $it").assertIsDisplayed().getBoundsInRoot()
            assertTrue("column $it ends at ${words.right}, the table at ${table.right}", words.right <= table.right)
        }
    }

    @Test
    fun `a table that can't fit is a card that says what it holds`() {
        show(wide)
        screen.onNodeWithText("Table · 9 columns · 7 rows").assertIsDisplayed()
        screen.onNodeWithText("Expand table · 7 rows").assertIsDisplayed()
    }

    @Test
    fun `a table longer than five rows is a card too, though its words fit`() {
        show(Block.Table((1..12).map { listOf(cell("Lamp $it"), cell("Hums")) }))
        screen.onNodeWithText("Expand table · 12 rows").assertIsDisplayed()
    }

    @Test
    fun `the card is a window five rows high, the table moves in it both ways, its heading and row names staying`() {
        show(wide)
        screen.onNodeWithText("Lamp 4").assertIsDisplayed()
        screen.onNodeWithText("Lamp 6").assertIsNotDisplayed()
        screen.onNodeWithTag("fade-end", useUnmergedTree = true).assertExists()
        screen.onNodeWithTag("fade-bottom", useUnmergedTree = true).assertExists()
        screen.onNodeWithTag("table").performTouchInput { swipeUp() }
        repeat(6) { screen.onNodeWithTag("table").performTouchInput { swipeLeft() } }
        screen.onNodeWithText("Lamp 6").assertIsDisplayed()
        screen.onNodeWithText("Name").assertIsDisplayed()
        screen.onNodeWithText("Column number 8").assertIsDisplayed()
    }

    @Test
    fun `links in the window work`() {
        var opened: LinkTarget? = null
        val linked = TableCell(listOf(Block.Paragraph(listOf(Span.Link("/scp-0001", listOf(Span.Text("See the lamp")))))))
        screen.setContent {
            RedactedTheme {
                Column(Modifier.width(360.dp)) {
                    BlockView(
                        Block.Table(
                            listOf(listOf(linked, cell("x"))) + (1..8).map {
                                listOf(cell("Lamp $it"), cell("Hums"))
                            },
                        ),
                        actions().copy(onLink = {
                            opened =
                                it
                        }),
                    )
                }
            }
        }
        screen.onNodeWithText("See the lamp").performFirstLinkClick()
        assertTrue("$opened", opened != null)
    }

    @Test
    fun `at the window's end the page carries on`() {
        val page = ScrollState(0)
        screen.setContent {
            RedactedTheme {
                Column(Modifier.width(360.dp).height(500.dp).verticalScroll(page)) {
                    BlockView(Block.Table((1..12).map { listOf(cell("Lamp $it"), cell("Hums")) }), actions())
                    repeat(20) { Text("After the table, line $it.") }
                }
            }
        }
        repeat(4) { screen.onNodeWithTag("table").performTouchInput { swipeUp() } }
        assertTrue("the page moved on: ${page.value}", page.value > 0)
        // Back at the top of the page, the window has stayed at its end.
        screen.runOnIdle { runBlocking { page.scrollTo(0) } }
        screen.onNodeWithText("Lamp 12").assertIsDisplayed()
    }

    @Test
    fun `the full table opens the way the phone is held, and only its mark turns it, until it is closed`() {
        show(wide)
        screen.onNodeWithText("Expand table · 7 rows").performClick()
        screen.onNodeWithTag("table-title").assertIsDisplayed()
        // Nothing is asked for: the screen stays as it is, and follows the phone.
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, screen.activity.requestedOrientation)
        screen.onNodeWithContentDescription("Turn sideways").performClick()
        screen.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, screen.activity.requestedOrientation)
        screen.onNodeWithContentDescription("Close").performClick()
        screen.onNodeWithTag("table-title").assertDoesNotExist()
        screen.onNodeWithText("Expand table · 7 rows").assertIsDisplayed()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, screen.activity.requestedOrientation)
    }

    @Test
    fun `the full table stays open while its card scrolls out of the page, as when the page turns sideways under it`() {
        val list = LazyListState()
        screen.setContent {
            RedactedTheme {
                LazyColumn(Modifier.height(600.dp), list) {
                    item { BlockView(wide, actions()) }
                    items(40) { Text("Filler line $it", Modifier.height(80.dp)) }
                }
            }
        }
        screen.onNodeWithText("Expand table · 7 rows").performClick()
        screen.onNodeWithContentDescription("Turn sideways").performClick()
        screen.onNodeWithTag("table-title").assertExists()
        screen.runOnIdle { runBlocking { list.scrollToItem(30) } }
        screen.onNodeWithTag("table-title").assertExists()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, screen.activity.requestedOrientation)
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp-land")
    fun `opened with the phone held sideways, the full table stays so, and its mark sets it upright and sideways again`() {
        show(wide)
        screen.onNodeWithText("Expand table · 7 rows").performClick()
        screen.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, screen.activity.requestedOrientation)
        screen.onNodeWithContentDescription("Turn upright").performClick()
        screen.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, screen.activity.requestedOrientation)
        screen.onNodeWithContentDescription("Turn sideways").performClick()
        screen.waitForIdle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, screen.activity.requestedOrientation)
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp")
    fun `on a tablet the window keeps its way up`() {
        show(wide)
        screen.onNodeWithText("Expand table · 7 rows").performClick()
        screen.onNodeWithTag("table-title").assertExists()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, screen.activity.requestedOrientation)
        screen.onNodeWithContentDescription("Turn upright").assertDoesNotExist()
    }

    @Test
    fun `a table that a fold in it makes too wide becomes a card`() {
        val fold = Block.Collapsible("+ Shelf", "- Shelf", listOf(text("Lamp".repeat(30))))
        show(Block.Table(listOf(listOf(cell("One"), TableCell(listOf(fold)), cell("Two")))))
        screen.onNodeWithText("Expand table", substring = true).assertDoesNotExist()
        screen.onNodeWithText("Shelf").performClick()
        screen.onNodeWithText("Expand table", substring = true).assertIsDisplayed()
    }

    @Test
    fun `a table too wide in large letters is whole again in small ones`() {
        var settings by mutableStateOf(ReaderSettings(textSize = 32))
        val table = Block.Table(listOf((1..4).map { cell("The lamp hums whenever it is shelf $it") }))
        screen.setContent {
            RedactedTheme {
                CompositionLocalProvider(LocalPageStyle provides settings.pageStyle()) { Column(Modifier.width(360.dp)) { BlockView(table, actions()) } }
            }
        }
        val card = screen.onNodeWithText("Expand table", substring = true)
        card.assertIsDisplayed()
        settings = ReaderSettings()
        screen.waitForIdle()
        card.assertDoesNotExist()
        settings = ReaderSettings(textSize = 32)
        screen.waitForIdle()
        card.assertIsDisplayed()
    }

    @Test
    fun `a card measured again at another width keeps its height meanwhile, so the page doesn't move`() {
        var room by mutableStateOf(360.dp)
        val heights = mutableListOf<Int>()
        screen.setContent {
            RedactedTheme {
                Box(Modifier.width(room)) {
                    TableBlock(
                        wide,
                        actions(),
                        Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            heights += placeable.height
                            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                        },
                    )
                }
            }
        }
        screen.onNodeWithText("Expand table · 7 rows").assertIsDisplayed()
        heights.clear()
        room = 340.dp
        screen.waitForIdle()
        screen.onNodeWithText("Expand table · 7 rows").assertIsDisplayed()
        assertTrue(heights.toString(), heights.isNotEmpty() && heights.none { it == 0 })
    }

    @Test
    fun `a flick on the table stops at its end, and the next one moves the page`() {
        val page = ScrollState(0)
        screen.setContent {
            RedactedTheme {
                Column(Modifier.size(360.dp, 500.dp).verticalScroll(page)) {
                    BlockView(wide, actions())
                    Box(Modifier.height(2000.dp))
                }
            }
        }
        screen.onNodeWithTag("table").performTouchInput { swipeUp(durationMillis = 60) }
        screen.waitForIdle()
        assertEquals("the page while the table moved", 0, page.value)
        screen.onNodeWithTag("table").performTouchInput { swipeUp(durationMillis = 60) }
        screen.waitForIdle()
        assertTrue("the page once the table is at its end", page.value > 0)
    }

    @Test
    fun `a second flick right after the first moves the page`() {
        val page = ScrollState(0)
        screen.setContent {
            RedactedTheme {
                Column(Modifier.size(360.dp, 500.dp).verticalScroll(page)) {
                    BlockView(wide, actions())
                    Box(Modifier.height(2000.dp))
                }
            }
        }
        screen.mainClock.autoAdvance = false
        screen.onNodeWithTag("table").performTouchInput { swipeUp(durationMillis = 60) }
        screen.mainClock.advanceTimeBy(150)
        assertEquals("the page while the table moved", 0, page.value)
        screen.onNodeWithTag("table").performTouchInput { swipeUp(durationMillis = 60) }
        screen.mainClock.advanceTimeBy(500)
        assertTrue("the page after the second flick", page.value > 0)
    }

    @Test
    fun `coming back from a link, the full table is where it was, down and across`() {
        var away by mutableStateOf(false)
        val long = wide.copy(
            rows = wide.rows.take(1) + (1..60).map { r -> listOf(cell("Lamp $r")) + (1..8).map { cell("Row $r, a long cell, number $it") } },
        )
        screen.setContent {
            val pages = rememberSaveableStateHolder()
            RedactedTheme { if (away) Text("Elsewhere") else pages.SaveableStateProvider("page") { BlockView(long, actions()) } }
        }
        screen.onNodeWithText("Expand table · 61 rows").performClick()
        val full = screen.onNode(hasTestTag("table") and hasAnyAncestor(isDialog()))
        repeat(2) { full.performTouchInput { swipeUp() } }
        repeat(2) { full.performTouchInput { swipeLeft() } }
        screen.waitForIdle()
        val cells = screen.onAllNodes(hasText("a long cell, number", substring = true) and hasAnyAncestor(isDialog()))
        val words = cells.fetchSemanticsNodes().indices.first { cells[it].isDisplayed() }
            .let { cells[it].fetchSemanticsNode().config[SemanticsProperties.Text].joinToString() }
        assertTrue("moved both ways: $words", !words.startsWith("Row 1,") && !words.endsWith("number 1"))
        val cell = screen.onNode(hasText(words) and hasAnyAncestor(isDialog()))
        val before = cell.getBoundsInRoot()
        repeat(2) {
            away = true
            screen.onNodeWithText("Elsewhere").assertIsDisplayed()
            away = false
            screen.waitForIdle()
            val now = cell.assertIsDisplayed().getBoundsInRoot()
            assertEquals(before.top.value, now.top.value, 1f)
            assertEquals(before.left.value, now.left.value, 1f)
        }
    }

    @Test
    fun `the clock over the full table can be read, on a light ground and on a dark one`() {
        var dark by mutableStateOf(false)
        screen.setContent { RedactedTheme(dark = dark) { Column(Modifier.width(360.dp)) { BlockView(wide, actions()) } } }
        screen.onNodeWithText("Expand table · 7 rows").performClick()
        screen.waitForIdle()
        val window = ShadowDialog.getLatestDialog().window!!
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        assertTrue("dark signs on light", bars.isAppearanceLightStatusBars && bars.isAppearanceLightNavigationBars)
        dark = true
        screen.waitForIdle()
        assertFalse("light signs on dark", bars.isAppearanceLightStatusBars || bars.isAppearanceLightNavigationBars)
    }
}
