package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onParent
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.LogField
import app.redacted.reader.model.LogLine
import app.redacted.reader.model.PictureCredit
import app.redacted.reader.model.Span
import coil3.size.pxOrElse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

class BlocksTest : ScreenTest() {
    private val pictures by lazy { MadeUpPictures(ApplicationProvider.getApplicationContext()) }

    /** Pictures load away from the screen's thread; the test waits for them like a reader would. */
    private fun loaded() = screen.apply {
        waitUntil(5000) { onAllNodesWithContentDescription("Picture").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun show(vararg blocks: Block, actions: BlockActions = actions()) = screen.setContent {
        RedactedTheme { WithPictures(pictures) { Column { blocks.forEach { BlockView(it, actions) } } } }
    }

    @Test
    fun `a fold says what it holds and turns its plus into a minus`() {
        show(Block.Collapsible("+ Interview log", "- Hide log", listOf(text("one two three"), picture("a.png"))))
        screen.onNodeWithText("1 IMAGE · 6 WORDS").assertIsDisplayed()
        screen.onNodeWithText("Interview log").assertIsDisplayed().performClick()
        screen.onNodeWithText("Hide log").assertIsDisplayed()
        screen.onNodeWithText("one two three").assertIsDisplayed()
    }

    @Test
    fun `a fold that warns says it is restricted`() {
        show(Block.Collapsible("< DO NOT ACCESS >", "< CLOSE >", listOf(text("one two"))))
        screen.onNodeWithText("RESTRICTED · 2 WORDS").assertIsDisplayed()
    }

    @Test
    fun `the text in an open fold starts where its heading's text starts`() {
        show(text("outside"), Block.Collapsible("+ Log", "- Log", listOf(text("inside"))))
        screen.onNodeWithText("Log").performClick()
        val heading = screen.onNodeWithText("Log", useUnmergedTree = true).getBoundsInRoot().left
        assertEquals(heading, screen.onNodeWithText("inside").getBoundsInRoot().left)
    }

    @Test
    fun `parts in a row are withheld as one, and the original opens at the first`() {
        val hints = mutableListOf<String?>()
        val odd = { hint: String -> Block.Unsupported("<div></div>", hint) }
        show(Block.Quote(listOf(odd("a"), odd("b"), odd("c"))), actions = actions().copy(onOpenOriginal = { hints += it }))
        screen.onNodeWithText("3 SEGMENTS WITHHELD").assertIsDisplayed()
        screen.onAllNodesWithText("WITHHELD", substring = true).assertCountEquals(1)
        screen.onNodeWithText("Access originals").performClick()
        screen.waitForIdle()
        assertEquals(listOf<String?>("a"), hints)
    }

    @Test
    fun `a part the reader can't draw is withheld, in the archive's voice`() {
        var opened = 0
        show(Block.Unsupported("<div></div>"), actions = actions().copy(onOpenOriginal = { opened++ }))
        screen.onNodeWithText("SEGMENT WITHHELD").assertIsDisplayed()
        screen.onNodeWithText("This portion resists transcription.").assertIsDisplayed()
        screen.onNodeWithText("Access original").performClick()
        screen.waitForIdle()
        assertEquals(1, opened)
    }

    @Test
    fun `a log shows its fields, its markers, and who says what, line by line`() {
        show(
            Block.Log(
                "Interview Log 0000-2",
                listOf(LogField("Interviewer", words("Dr. Vale"))),
                listOf(
                    LogLine.Marker("<Begin Log>"),
                    LogLine.Said("Dr. Vale", words("What did you hear?")),
                    LogLine.Said("SCP-0000", words("Nothing.")),
                    LogLine.Said("SCP-0000", words("Not a thing."), continued = true),
                    LogLine.Action(words("[SCP-0000 is silent.]")),
                    LogLine.Marker("<End Log>"),
                ),
            ),
        )
        screen.onNodeWithText("INTERVIEW LOG 0000-2").assertIsDisplayed()
        screen.onNodeWithText("Interviewer").assertIsDisplayed()
        screen.onNodeWithText("<Begin Log>").assertIsDisplayed()
        // A screen reader hears the speaker with the words; the name shows once for a speaker going on.
        screen.onNodeWithText("Dr. Vale: What did you hear?").assertIsDisplayed()
        screen.onAllNodesWithText("SCP-0000", substring = true).assertCountEquals(2)
        screen.onNodeWithText("Not a thing.", substring = true).assertIsDisplayed()
        screen.onNodeWithText("[SCP-0000 is silent.]", substring = true).assertIsDisplayed()
        // No numbers: the lines are what was said, not a transcript to cite.
        listOf("01", "02", "03", "04", "1", "2").forEach { screen.onNodeWithText(it, useUnmergedTree = true).assertDoesNotExist() }
        // The log's head is the top of its own card.
        val card = screen.onNodeWithTag("log").getBoundsInRoot()
        val title = screen.onNodeWithText("INTERVIEW LOG 0000-2").getBoundsInRoot()
        assertTrue("$title in $card", title.top >= card.top && title.bottom <= card.bottom && title.top - card.top < 24.dp)
    }

    @Test
    fun `each clipping has its own switch, and keeps it when the screen is built anew`() {
        val one = Block.Clipping(
            words("The Evening Lamp"),
            words("Since the first light"),
            listOf(words("Third of May")),
            listOf(words("Lamp hums all night")),
            listOf(text("Seen again.")),
        )
        val two = one.copy(masthead = words("The Morning Chair"))
        val restore = StateRestorationTester(screen)
        restore.setContent {
            RedactedTheme {
                Column {
                    BlockView(one, actions())
                    BlockView(two, actions())
                }
            }
        }
        val newsprint = screen.onAllNodesWithText("Newsprint")
        val plain = screen.onAllNodesWithText("Plain")
        newsprint.assertCountEquals(2)
        plain[0].assertIsNotSelected().performClick()
        plain[0].assertIsSelected()
        newsprint[1].assertIsSelected()
        plain[1].assertIsNotSelected()
        restore.emulateSavedInstanceStateRestore()
        screen.onAllNodesWithText("Plain")[0].assertIsSelected()
        screen.onAllNodesWithText("Newsprint")[1].assertIsSelected()
    }

    @Test
    fun `a section's name is a heading above its text, and shown once`() {
        show(bold("Description:"), Block.Heading(1, words("Test log")))
        screen.onAllNodesWithText("Description", substring = true).assertCountEquals(1)
        screen.onAllNodes(isHeading()).assertCountEquals(2)
        screen.onNodeWithText("Description").assertIsDisplayed()
        screen.onNodeWithText("It hums.").assertIsDisplayed()
    }

    @Test
    fun `inside a quote nothing is taken apart`() {
        show(Block.Quote(listOf(bold("Note:"))))
        screen.onNodeWithText("Note: It hums.").assertIsDisplayed()
        screen.onAllNodes(isHeading()).assertCountEquals(0)
    }

    @Test
    fun `redactions are read out as a word`() {
        show(text("Dr. ████ left."))
        screen.onNodeWithText("Dr. redacted left.").assertIsDisplayed()
    }

    @Test
    fun `a picture is never wider than the wiki shows it, nor stretched past its own pixels`() {
        show(picture("wide.jpg").copy(width = 256), picture("small.jpg"))
        loaded()
        screen.waitForIdle()
        val widths = screen.onAllNodesWithContentDescription("Picture").fetchSemanticsNodes().map {
            with(screen.density) { it.size.width.toDp() }
        }
        assertEquals(2, widths.size)
        assertEquals(256f, widths[0].value, 1f)
        assertEquals(120f, widths[1].value, 1f)
        screen.onAllNodesWithTag("expand", useUnmergedTree = true).assertCountEquals(2)
    }

    @Test
    @Config(qualifiers = "mdpi")
    fun `a small picture keeps its own size when the page is built anew, also where a dp is one pixel`() {
        val restore = StateRestorationTester(screen)
        restore.setContent { RedactedTheme { WithPictures(pictures) { Column { BlockView(picture("small.jpg"), actions()) } } } }
        fun width() = loaded().run {
            waitForIdle()
            onAllNodesWithContentDescription("Picture").fetchSemanticsNodes().single().size.width
        }
        assertEquals(120, width())
        restore.emulateSavedInstanceStateRestore()
        assertEquals(120, width())
    }

    @Test
    fun `a picture has its own proportions, its caption and who made it`() {
        val credit = PictureCredit("wide.jpg", "Ann Vale", "CC BY 2.0", "https://photos.example.org/1")
        show(picture("wide.jpg", credit = credit), picture("tall.jpg"))
        screen.onNodeWithText("Caption of wide.jpg").assertIsDisplayed()
        screen.onNodeWithText("ATTRIBUTED: Ann Vale · CC BY 2.0 · photos.example.org").assertIsDisplayed()
        screen.onNodeWithText("ATTRIBUTION WITHHELD").assertExists()
        val (wide, tall) = screen.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Picture")))
            .fetchSemanticsNodes().map { it.size }
        assertEquals(2f, wide.width.toFloat() / wide.height, 0.05f)
        assertEquals(0.5f, tall.width.toFloat() / tall.height, 0.05f)
    }

    @Test
    fun `a picture that can't be shown says so and keeps its caption`() {
        show(picture("broken.jpg"), Block.Image("file:///etc/hosts", words("Strange address")))
        // The loader answers from another thread.
        screen.waitUntil(5000) { screen.onAllNodesWithText("EXHIBIT NOT RECOVERED").fetchSemanticsNodes().size == 2 }
        screen.onNodeWithText("Caption of broken.jpg").assertIsDisplayed()
        screen.onNodeWithText("Strange address").assertIsDisplayed()
        screen.onNodeWithText("Retry").performClick()
        screen.waitForIdle()
        assertEquals(2, pictures.asked.size)
    }

    @Test
    fun `tried again, a picture that still can't be shown never blinks`() {
        show(picture("broken.jpg"))
        screen.waitUntil(5000) { screen.onAllNodesWithText("EXHIBIT NOT RECOVERED").fetchSemanticsNodes().isNotEmpty() }
        screen.mainClock.autoAdvance = false
        screen.onNodeWithText("Retry").performClick()
        repeat(30) {
            screen.mainClock.advanceTimeByFrame()
            // The loader answers from another thread.
            Thread.sleep(5)
            screen.onNodeWithText("EXHIBIT NOT RECOVERED").assertExists()
        }
        assertEquals(2, pictures.asked.size)
    }

    @Test
    fun `a picture elsewhere isn't asked for before the reader says so`() {
        var always = 0
        show(picture("wide.jpg", server = "pictures.example.org"), actions = actions { always++ })
        screen.onNodeWithText("EXTERNAL EXHIBIT · PICTURES.EXAMPLE.ORG").assertIsDisplayed()
        screen.onNodeWithText("Held outside the archive.").assertIsDisplayed()
        assertEquals(emptyList<String>(), pictures.asked)
        screen.onNodeWithText("Always show these").performClick()
        screen.waitForIdle()
        assertEquals(1, always)
        screen.onNodeWithText("Show picture").performClick()
        loaded().onNodeWithContentDescription("Picture").assertIsDisplayed()
        assertEquals(listOf("https://pictures.example.org/wide.jpg"), pictures.asked)
    }

    @Test
    fun `with always, it loads by itself`() {
        show(picture("wide.jpg", server = "pictures.example.org"), actions = actions(always = true))
        loaded().onNodeWithContentDescription("Picture").assertIsDisplayed()
    }

    @Test
    fun `a picture opens alone, with its source, and closes`() {
        val links = mutableListOf<LinkTarget>()
        val credit = PictureCredit("wide.jpg", "Ann Vale", sourceUrl = "https://photos.example.org/1")
        show(picture("wide.jpg", credit = credit), actions = actions(links::add))
        loaded().onNodeWithContentDescription("Picture").performClick()
        screen.onNodeWithText("photos.example.org", useUnmergedTree = true).performClick()
        screen.waitForIdle()
        assertEquals(listOf<LinkTarget>(LinkTarget.Web("https://photos.example.org/1")), links)
        screen.onNodeWithContentDescription("Close").performClick()
        screen.onNodeWithContentDescription("Close").assertDoesNotExist()
    }

    @Test
    fun `a tall picture is asked for in full width, not in the size of the empty room`() {
        show(picture("tall.jpg"))
        screen.waitForIdle()
        val (width, height) = pictures.sizes.single()
        assertEquals(
            screen.onNodeWithText("Caption of tall.jpg").onParent().fetchSemanticsNode().size.width.toFloat(),
            width.pxOrElse {
                0
            }.toFloat(),
            4f,
        )
        assertTrue("$height", height.pxOrElse { Int.MAX_VALUE } >= 2 * width.pxOrElse { 0 })
    }

    @Test
    fun `links in the names of sections can be tapped`() {
        val links = mutableListOf<LinkTarget>()
        val link = Span.Link("/document-x", words("Document X"))
        show(
            Block.Heading(2, listOf(link)),
            Block.Paragraph(listOf(Span.Bold(listOf(link)), Span.Text(": Words."))),
            actions = actions(links::add),
        )
        val names = screen.onAllNodes(isHeading())
        names.assertCountEquals(2)
        names[0].performFirstLinkClick()
        names[1].performFirstLinkClick()
        assertEquals(List(2) { LinkTarget.File("document-x") }, links)
    }

    @Test
    fun `redactions are a word in names and folds too`() {
        show(Block.Heading(2, words("Addendum ███-1")), Block.Collapsible("+ Log ██", "-", emptyList()))
        screen.onNodeWithText("Addendum redacted-1").assertIsDisplayed()
        screen.onNodeWithText("Log redacted").assertIsDisplayed()
    }

    @Test
    fun `a link beside a redaction stays a link, also for TalkBack`() {
        show(Block.Paragraph(listOf(Span.Text("Dr. ██ saw "), Span.Link("/scp-096", words("the ███ one")))))
        val text = screen.onNodeWithText("Dr. redacted saw the redacted one").fetchSemanticsNode().config[SemanticsProperties.Text].single()
        assertEquals(1, text.getLinkAnnotations(0, text.length).size)
    }

    @Test
    fun `the card about a page of the wiki isn't hidden behind the picture`() {
        val links = mutableListOf<LinkTarget>()
        show(
            picture("wide.jpg", credit = PictureCredit("wide.jpg", "Ann Vale", sourceUrl = "https://scpwiki.com/art-hub")),
            actions = actions(links::add),
        )
        loaded().onNodeWithContentDescription("Picture").performClick()
        screen.onNodeWithText("scpwiki.com", useUnmergedTree = true).performClick()
        screen.waitForIdle()
        assertEquals(listOf<LinkTarget>(LinkTarget.File("art-hub")), links)
        screen.onNodeWithContentDescription("Close").assertDoesNotExist()
    }

    @Test
    fun `the text being read stays when a wide picture above it arrives`() {
        var height = 0
        stays("slow-wide.jpg", scrolled = 60) { list ->
            val now = screen.runOnIdle { list.layoutInfo.visibleItemsInfo.first { it.index == 1 }.size }
            if (height == 0) height = now
            now < height
        }
    }

    @Test
    fun `the text being read stays when a picture above it fails`() {
        stays("late.jpg") { screen.onAllNodesWithText("Retry").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `the text being read stays when a picture above it arrives`() {
        var height = 0
        stays("slow.jpg") { list ->
            val now = screen.runOnIdle { list.layoutInfo.visibleItemsInfo.first { it.index == 1 }.size }
            if (height == 0) height = now
            now > height
        }
    }

    private fun stays(name: String, scrolled: Int = 200, changed: (LazyListState) -> Boolean) {
        // Enough above it, so the list can move up when the picture gets lower.
        val blocks = listOf(text("First. ".repeat(200)), picture(name)) + List(40) { text("Paragraph $it.") }
        lateinit var list: LazyListState
        screen.setContent {
            list = rememberLazyListState()
            RedactedTheme {
                WithPictures(pictures) {
                    LazyColumn(state = list) { itemsIndexed(blocks) { index, block -> BlockView(block, actions().holding(list, index)) } }
                }
            }
        }
        // The picture at the top, partly above the screen.
        screen.runOnIdle { list.requestScrollToItem(1, scrolled) }
        screen.onNodeWithText("Caption of $name").assertIsDisplayed()
        changed(list)
        val before = screen.onNodeWithText("Paragraph 1.").getBoundsInRoot().top
        pictures.arrive.complete(Unit)
        repeat(100) { if (!changed(list)) Thread.sleep(20) }
        assertTrue("nothing happened", changed(list))
        assertEquals(before.value, screen.onNodeWithText("Paragraph 1.").getBoundsInRoot().top.value, 1f)
    }
}
