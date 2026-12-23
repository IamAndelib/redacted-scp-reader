package app.redacted.reader.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import app.redacted.reader.ScreenTest
import app.redacted.reader.archive.LocalStacks
import app.redacted.reader.archive.Stacks
import app.redacted.reader.archive.madeUpStacks
import app.redacted.reader.data.Opened
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Acs
import app.redacted.reader.model.Article
import app.redacted.reader.model.ArticleFlag
import app.redacted.reader.model.Block
import app.redacted.reader.model.ClassLabel
import app.redacted.reader.model.Credit
import app.redacted.reader.model.DisruptionClass
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.Proposal
import app.redacted.reader.model.RiskClass
import app.redacted.reader.model.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

internal fun bold(text: String) = Block.Paragraph(listOf(Span.Bold(listOf(Span.Text(text))), Span.Text(" It hums.")))

internal val Lamp = Article(
    "scp-173",
    "SCP-173",
    "https://scpwiki.com/scp-173",
    classes = listOf(ClassLabel(ObjectClass.EUCLID)),
    credits = listOf(Credit("Ann Vale")),
    blocks = listOf(bold("Special Containment Procedures:"), bold("Description:"), Block.Image("a.jpg")),
)

class OpeningTest : ScreenTest() {
    private var state by mutableStateOf<ReaderState>(ReaderState.Loading)
    private var there by mutableStateOf(true)
    private val taps = mutableListOf<String>()
    private var copyFrom by mutableStateOf<Long?>(null)

    private fun open(slug: String = "scp-173") = screen.setContent {
        RedactedTheme {
            AnimatedVisibility(there, enter = EnterTransition.None, exit = ExitTransition.None) {
                OpeningScreen(slug, state, transition, { taps += "read" }, { taps += "back" }, { taps += "again" }, copyFrom = copyFrom, onStart = { taps += "start" })
            }
        }
    }

    @Test
    fun `a slow file shows the bars in its folder until the page is there`() {
        open()
        screen.waitForIdle()
        screen.mainClock.advanceTimeBy(400)
        screen.onNodeWithText("DECLASSIFYING…").assertIsDisplayed()
        state = ReaderState.Shown(Lamp)
        screen.waitForIdle()
        screen.onNodeWithText("DECLASSIFYING…").assertDoesNotExist()
    }

    @Test
    fun `the folder shows the number before the page is there`() {
        open()
        screen.onNodeWithText("173").assertIsDisplayed()
        screen.onNodeWithText("SUMMARY").assertDoesNotExist()
        screen.onNodeWithText("Read", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the summary says what is in the file`() {
        open()
        state = ReaderState.Shown(Lamp)
        listOf("SUMMARY", "Euclid", "Has to be watched", "2 sections", "1 picture").forEach {
            screen.onNodeWithText(it).assertIsDisplayed()
        }
        screen.onNodeWithText("Read · 1 min").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        screen.waitForIdle()
        assertEquals(listOf("read"), taps)
    }

    @Test
    fun `the summary names author, license and source as facts, none of them a link`() {
        open()
        state = ReaderState.Shown(Lamp)
        listOf("AUTHOR" to "Ann Vale", "LICENSE" to "CC BY-SA 3.0", "SOURCE" to "scpwiki.com").forEach { (label, value) ->
            screen.onNode(hasText(label) and hasText(value)).assertIsDisplayed().assert(hasClickAction().not())
        }
        screen.onNodeWithText("by Ann Vale", substring = true).assertDoesNotExist()
    }

    @Test
    fun `a summary leaves out an author its page doesn't name`() {
        open()
        state = ReaderState.Shown(Lamp.copy(credits = emptyList()))
        screen.onNodeWithText("AUTHOR").assertDoesNotExist()
        screen.onNodeWithText("LICENSE").assertIsDisplayed()
    }

    @Test
    fun `the summary also says how disruptive and risky it is`() {
        open()
        state = ReaderState.Shown(Lamp.copy(acs = Acs(ObjectClass.EUCLID, 2, null, DisruptionClass.VLAM, RiskClass.CAUTION)))
        listOf("Disruption", "Vlam", "Risk", "Caution").forEach { screen.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    @Config(qualifiers = "w740dp-h360dp-land-xhdpi")
    fun `it also fits a phone held sideways`() {
        open()
        state = ReaderState.Shown(Lamp)
        listOf("173", "SUMMARY", "Euclid", "Read · 1 min").forEach { screen.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun `a file without class says nothing about one`() {
        state =
            ReaderState.Shown(
                Lamp.copy(classes = emptyList(), credits = emptyList(), blocks = listOf(Block.Paragraph(listOf(Span.Text("It hums."))))),
            )
        open()
        screen.onNodeWithText("Read · 1 min").assertIsDisplayed()
        screen.onNodeWithText("FILE").assertIsDisplayed()
        screen.onAllNodesWithText("class", substring = true, ignoreCase = true).fetchSemanticsNodes().let { assertTrue(it.isEmpty()) }
        screen.onNodeWithText("In this file").assertDoesNotExist()
        screen.onNodeWithText("CC BY-SA 3.0").assertIsDisplayed()
    }

    @Test
    fun `tried again, the folder stays as it is until there is an answer, and says it waits when that takes long`() {
        open()
        state = ReaderState.Problem(ProblemKind.OFFLINE)
        screen.waitForIdle()
        val folder = screen.onNodeWithTag(FOLDER).fetchSemanticsNode().boundsInRoot
        screen.mainClock.autoAdvance = false
        fun shows(next: ReaderState, ms: Long) {
            screen.runOnUiThread {
                state = next
                Snapshot.sendApplyNotifications()
            }
            screen.mainClock.advanceTimeBy(ms)
        }
        // Without a connection the answer is there at once: nothing moves in between.
        shows(ReaderState.Loading, 100)
        screen.onNodeWithText("NOT ON THIS DEVICE").assertIsDisplayed()
        assertEquals(folder, screen.onNodeWithTag(FOLDER).fetchSemanticsNode().boundsInRoot)
        shows(ReaderState.Problem(ProblemKind.OFFLINE), 100)
        assertEquals(folder, screen.onNodeWithTag(FOLDER).fetchSemanticsNode().boundsInRoot)
        shows(ReaderState.Loading, 400)
        screen.onNodeWithText("NOT ON THIS DEVICE").assertDoesNotExist()
        screen.onNodeWithText("DECLASSIFYING…").assertIsDisplayed()
    }

    @Test
    fun `a problem shows in the folder's place and keeps its messages`() {
        open()
        state = ReaderState.Problem(ProblemKind.OFFLINE)
        screen.onNodeWithText("NO SECURE LINK").assertIsDisplayed()
        screen.onNodeWithText("NOT ON THIS DEVICE").assertIsDisplayed()
        screen.onNodeWithText("Retry").performClick()
        state = ReaderState.Problem(ProblemKind.FAILED)
        screen.onNodeWithText("ARCHIVE UNRESPONSIVE").assertIsDisplayed()
        screen.onNodeWithText("Retry in a moment.").assertIsDisplayed()
        state = ReaderState.Problem(ProblemKind.NOT_FOUND)
        screen.onNodeWithText("NO FILE ON RECORD").assertIsDisplayed()
        screen.onNodeWithText("This number was never assigned.").assertIsDisplayed()
        // One way back: the arrow at the top, no second button.
        screen.onNodeWithText("Back").assertDoesNotExist()
        screen.onNodeWithText("Retry").assertDoesNotExist()
        assertEquals(listOf("again"), taps)
    }

    @Test
    fun `going back during the opening runs it backwards from there`() {
        there = false
        open()
        screen.mainClock.autoAdvance = false
        fun width() = screen.onNodeWithText("173").getBoundsInRoot().width.value
        fun turn(to: Boolean) {
            screen.runOnUiThread {
                there = to
                Snapshot.sendApplyNotifications()
            }
            screen.mainClock.advanceTimeBy(64)
        }
        turn(true)
        val growing = List(8) {
            screen.mainClock.advanceTimeBy(16)
            width()
        }
        assertTrue("$growing", growing.last() > growing.first())
        turn(false)
        val shrinking = List(6) { width().also { screen.mainClock.advanceTimeBy(16) } }
        assertEquals(shrinking.sortedDescending(), shrinking)
        assertTrue("$growing $shrinking", shrinking.first() < growing.last() * 1.2f && shrinking.last() < shrinking.first())
        screen.mainClock.advanceTimeBy(1000)
        screen.onNodeWithText("173").assertDoesNotExist()
    }

    @Test
    fun `after a back swipe that was let go, the summary is out of its folder`() {
        // Where Android leaves the screen then: on its way back from gone, the folder already in its place.
        val shown = SeekableTransitionState(EnterExitState.PostExit)
        screen.setContent {
            RedactedTheme {
                OpeningScreen("scp-173", ReaderState.Shown(Lamp), rememberTransition(shown), {}, {}, {})
                LaunchedEffect(Unit) { shown.seekTo(1f, EnterExitState.Visible) }
            }
        }
        screen.mainClock.advanceTimeBy(2000)
        val summary = screen.onNodeWithText("SUMMARY").getBoundsInRoot()
        val folder = screen.onNodeWithText("173").getBoundsInRoot()
        assertTrue("summary at ${summary.top}, folder at ${folder.top}", summary.top < folder.top - 200.dp)
    }

    /** The folder's front as it is drawn, [part] of the way to its place. */
    private fun folderAt(part: Float, from: Rect?): Rect {
        val shown = SeekableTransitionState(EnterExitState.PreEnter)
        screen.setContent {
            RedactedTheme {
                val transition = rememberTransition(shown)
                OpeningScreen("scp-173", ReaderState.Loading, transition, {}, {}, {}, from)
                LaunchedEffect(Unit) { shown.seekTo(part, EnterExitState.Visible) }
            }
        }
        screen.waitForIdle()
        return screen.onNodeWithTag(FOLDER, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    }

    private val tapped = Rect(48f, 700f, 216f, 832f)

    @Test
    fun `the folder starts on the folder that was tapped, as large as that`() {
        val folder = folderAt(0f, tapped)
        assertEquals(tapped.center.x, folder.center.x, 3f)
        assertEquals(tapped.center.y, folder.center.y, 3f)
        assertTrue("$folder in $tapped", folder.width <= tapped.width + 1 && folder.height <= tapped.height + 1 && folder.width > tapped.width / 2)
    }

    @Test
    fun `halfway it is between the shelf and its place`() {
        val folder = folderAt(0.2f, tapped)
        assertTrue("$folder", folder.width > tapped.width && folder.center.x > tapped.center.x && folder.center.x < 411f)
    }

    @Test
    fun `in its place it no longer matters where it came from`() = assertEquals(411f, folderAt(1f, tapped).center.x, 3f)

    @Test
    fun `without a place it comes up from the query`() {
        val folder = folderAt(0f, null)
        assertEquals(411f, folder.center.x, 3f)
        assertTrue("$folder", folder.top > 1400f)
    }

    @Test
    fun `turned since, the folder fades where it is instead of going to a place that is gone`() {
        val turned = tapped.translate(0f, 1782f)
        assertTrue(folderAt(0f, turned).width > 600f)
    }

    @Test
    fun `when the window has another size than at the tap, the folder fades in its place`() {
        var wide by mutableStateOf(false)
        val shown = SeekableTransitionState(EnterExitState.PreEnter)
        screen.setContent {
            val window = object : WindowInfo by LocalWindowInfo.current {
                override val containerSize = if (wide) IntSize(1000, 1700) else IntSize(822, 1782)
            }
            CompositionLocalProvider(LocalWindowInfo provides window) {
                RedactedTheme { OpeningScreen("scp-173", ReaderState.Loading, rememberTransition(shown), {}, {}, {}, tapped) }
            }
        }
        val small = screen.onNodeWithTag(FOLDER, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        wide = true
        screen.waitForIdle()
        val large = screen.onNodeWithTag(FOLDER, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("$small, $large", small.width <= tapped.width + 1 && large.width > 600f)
    }

    @Test
    @Config(qualifiers = "w740dp-h360dp-land-xhdpi")
    fun `also from right to left, on a phone held sideways, it starts where it was tapped`() {
        val place = Rect(1100f, 300f, 1268f, 432f)
        val shown = SeekableTransitionState(EnterExitState.PreEnter)
        screen.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RedactedTheme { OpeningScreen("scp-173", ReaderState.Loading, rememberTransition(shown), {}, {}, {}, place) }
            }
        }
        val folder = screen.onNodeWithTag(FOLDER, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(place.center.x, folder.center.x, 3f)
    }

    @Test
    fun `a file that was started offers to go on, or to start again`() {
        state = ReaderState.Shown(Lamp, Resume(listOf(1), 0.5f, emptyList(), 4))
        open()
        screen.onNodeWithText("Resume · 4 min left").assertHeightIsAtLeast(48.dp).performClick()
        screen.onNodeWithText("From the start").assertHeightIsAtLeast(48.dp).performClick()
        screen.waitForIdle()
        assertEquals(listOf("read", "start"), taps)
        screen.onNodeWithText("REVISED SINCE LAST ACCESS").assertDoesNotExist()
    }

    @Test
    fun `the summary says that the text is new, or from when the copy is`() {
        state = ReaderState.Shown(Lamp, revised = true)
        open()
        screen.onNodeWithText("REVISED SINCE LAST ACCESS").assertIsDisplayed()
        screen.onNodeWithText("COPY OF").assertDoesNotExist()
        copyFrom = 1_797_940_800_000
        screen.onNodeWithText("COPY OF").assertExists()
        screen.onNodeWithText("Dec 22, 2026").assertExists()
    }

    @Test
    fun `the summary says what the page warns about, and whether it is for adults`() {
        state = ReaderState.Shown(Lamp.copy(contentWarnings = listOf("Gore", "Moths"), flags = setOf(ArticleFlag.ADULT)))
        open()
        screen.onNodeWithText("CONTENT WARNING").assertIsDisplayed()
        screen.onNodeWithText("Gore · Moths").assertIsDisplayed()
        screen.onNodeWithContentDescription("For adults").assertIsDisplayed()
        state = ReaderState.Shown(Lamp.copy(contentWarnings = listOf("Moths")))
        screen.onNodeWithText("Moths").assertIsDisplayed()
        screen.onNodeWithContentDescription("For adults").assertDoesNotExist()
        state = ReaderState.Shown(Lamp)
        screen.onNodeWithText("CONTENT WARNING").assertDoesNotExist()
    }

    @Test
    fun `a file that takes hours says so`() {
        fun words(count: Int) = listOf(Block.Paragraph(listOf(Span.Text("lamp ".repeat(count)))))
        state = ReaderState.Shown(Lamp.copy(blocks = words(435 * 240)))
        open()
        screen.onNodeWithText("Read · 7 h 15 min").assertIsDisplayed()
        state = ReaderState.Shown(Lamp.copy(blocks = words(120 * 240)))
        screen.onNodeWithText("Read · 2 h").assertIsDisplayed()
    }

    @Test
    fun `a file that covers its pictures says so when it has no words of its own for it`() {
        state = ReaderState.Shown(Lamp.copy(flags = setOf(ArticleFlag.OBSCURES)))
        open()
        screen.onNodeWithText("CONTENT WARNING").assertIsDisplayed()
        screen.onNodeWithText("Obscured pictures").assertIsDisplayed()
    }

    @Test
    fun `a warning too long for the summary is announced`() {
        state = ReaderState.Shown(Lamp.copy(flags = setOf(ArticleFlag.WARNED)))
        open()
        screen.onNodeWithText("CONTENT WARNING").assertIsDisplayed()
        screen.onNodeWithText("Stated inside the file").assertIsDisplayed()
    }

    @Test
    fun `the folder of a numbered file says what it is called, before its page is there`() {
        val stacks = madeUpStacks()
        screen.setContent {
            RedactedTheme {
                CompositionLocalProvider(LocalStacks provides stacks) {
                    AnimatedVisibility(true) { OpeningScreen("scp-173", state, transition, {}, {}, {}) }
                }
            }
        }
        screen.onNodeWithText("173").assertIsDisplayed()
        screen.onNodeWithText(stacks.file(173).title).assertIsDisplayed()
        state = ReaderState.Shown(Lamp)
        screen.waitForIdle()
        screen.onNodeWithText(stacks.file(173).title).assertIsDisplayed()
    }

    @Test
    fun `a file of 001 says so on its folder and in its summary, with its own title`() {
        val stacks = Stacks(emptyMap(), Opened(emptyList(), emptyMap()), listOf(Proposal("lamp-duty", "Lamp Duty", "Dr. Lamp", 0))) { null }
        state = ReaderState.Shown(Lamp.copy(slug = "lamp-duty", title = "Lamp Duty"))
        screen.setContent {
            RedactedTheme {
                CompositionLocalProvider(LocalStacks provides stacks) {
                    AnimatedVisibility(true, enter = EnterTransition.None, exit = ExitTransition.None) {
                        OpeningScreen("lamp-duty", state, transition, {}, {}, {})
                    }
                }
            }
        }
        listOf("001", "Lamp Duty", "SCP-001").forEach { screen.onNodeWithText(it).assertExists() }
        screen.onNodeWithText("Ann Vale").assertExists()
        screen.onNodeWithText("CODE NAME").assertDoesNotExist()
        // A page that names nobody: then what the list knows.
        state = ReaderState.Shown(Lamp.copy(slug = "lamp-duty", title = "Lamp Duty", credits = emptyList()))
        listOf("CODE NAME", "Dr. Lamp").forEach { screen.onNodeWithText(it).assertExists() }
    }
}
