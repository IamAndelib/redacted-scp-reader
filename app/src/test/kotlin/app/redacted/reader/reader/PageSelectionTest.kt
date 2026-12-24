package app.redacted.reader.reader

import android.content.ClipboardManager
import android.content.Context
import android.widget.Magnifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.test.core.app.ApplicationProvider
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Span
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

/** The magnifier over a selection needs a real screen. */
@Implements(Magnifier::class)
class NoMagnifier {
    @Implementation
    fun show(x: Float, y: Float) = Unit

    @Implementation
    fun show(x: Float, y: Float, magnifierX: Float, magnifierY: Float) = Unit

    @Implementation
    fun update() = Unit

    @Implementation
    fun dismiss() = Unit
}

/** Words of the file are selected by a long touch and copied, as anywhere in Android. */
@OptIn(ExperimentalTestApi::class)
@Config(shadows = [NoMagnifier::class])
class PageSelectionTest : ScreenTest() {
    private var bars = true
    private var opened: String? = null

    private fun open(vararg blocks: Block) = screen.setContent {
        RedactedTheme {
            ArticleView(
                Article("scp-0000", "SCP-0000", "https://scpwiki.com/scp-0000", blocks = blocks.toList()),
                ReaderSettings(),
                {},
                {},
                { opened = it },
                {},
                {},
                null,
                onBars = { bars = it },
            ) {}
        }
    }

    private val page get() = screen.onNodeWithTag("article")

    /** Where a line of words begins and ends, a little inside. */
    private fun SemanticsNodeInteraction.ends() = fetchSemanticsNode().boundsInRoot.let {
        Offset(it.left + 4, it.center.y) to Offset(it.right - 4, it.center.y)
    }

    private val clipboard get() = ApplicationProvider.getApplicationContext<Context>().getSystemService(ClipboardManager::class.java)

    private fun copied(): String? {
        page.performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.C) } }
        screen.waitForIdle()
        return clipboard.primaryClip?.getItemAt(0)?.text?.toString()
    }

    private fun hold(from: Offset, to: Offset = from) {
        page.performTouchInput {
            down(from)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            moveTo(from)
            moveTo((from + to) / 2f)
            moveTo(to)
            up()
        }
        screen.waitForIdle()
    }

    @Test
    fun `two paragraphs are copied with a line between them`() {
        open(text("The lamp hums."), text("Nobody lit it."))
        hold(screen.onNodeWithText("The lamp hums.").ends().first, screen.onNodeWithText("Nobody lit it.").ends().second)
        assertEquals("The lamp hums.\nNobody lit it.", copied())
    }

    @Test
    fun `the head of a fold between them is left out`() {
        open(text("The lamp hums."), Block.Collapsible("Open the drawer", "Close the drawer", listOf(text("A key."))), text("Nobody lit it."))
        hold(screen.onNodeWithText("The lamp hums.").ends().first, screen.onNodeWithText("Nobody lit it.").ends().second)
        assertEquals("The lamp hums.\nNobody lit it.", copied())
    }

    @Test
    fun `a link among the words is selected with them, not followed`() {
        open(Block.Paragraph(words("See ") + Span.Link("/scp-0001", words("SCP-0001")) + words(" too.")))
        val (start, end) = screen.onNodeWithText("See SCP-0001 too.").ends()
        hold(start, end)
        assertEquals("See SCP-0001 too." to null, copied() to opened)
    }

    @Test
    fun `a tap on the page ends the selection`() {
        open(*Array(30) { text("Shelf $it hums.") })
        hold(screen.onNodeWithText("Shelf 2 hums.").ends().first)
        assertEquals("Shelf", copied())
        clipboard.clearPrimaryClip()
        page.performTouchInput { click(center) }
        screen.waitForIdle()
        assertEquals(null, copied())
    }

    @Test
    fun `a long touch leaves the bars as they are`() {
        open(*Array(30) { text("Shelf $it hums.") })
        val height = page.fetchSemanticsNode().boundsInRoot.center.y
        hold(Offset(60f, height))
        assertEquals(true, bars)
    }
}
