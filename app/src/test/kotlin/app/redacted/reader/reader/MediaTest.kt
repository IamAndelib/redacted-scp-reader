package app.redacted.reader.reader

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Article
import app.redacted.reader.model.Block
import app.redacted.reader.model.Footnote
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.Span
import app.redacted.reader.room.FootageScreen
import app.redacted.reader.room.GrowingStills
import app.redacted.reader.room.StillRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.util.DataSource

class MediaTest : ScreenTest() {
    private val pictures by lazy { MadeUpPictures(screen.activity) }

    private fun web(view: View = screen.activity.window.decorView): WebView? = view as? WebView
        ?: (view as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { web(group.getChildAt(it)) } }

    private fun page(vararg blocks: Block, onVideo: (Block.Video, String) -> Unit = { _, _ -> }) {
        var settings by mutableStateOf(ReaderSettings())
        screen.setContent {
            RedactedTheme {
                WithPictures(pictures) {
                    ReadingPage(
                        "SCP-0000",
                        ReaderState.Shown(
                            Article("scp-0000", "SCP-0000", "https://scpwiki.com/scp-0000", blocks = blocks.toList()),
                        ),
                        settings, {
                            settings =
                                it(settings)
                        }, {}, {}, {}, {}, {}, onVideo = onVideo,
                    )
                }
            }
        }
    }

    private fun sound(url: String) = Block.Paragraph(listOf(Span.Text("Hear "), Span.Link(url, words("the tape")), Span.Text(".")))

    @Test
    fun `a footnote that is a picture shows it`() {
        screen.setContent {
            RedactedTheme {
                WithPictures(pictures) {
                    Column { FootnoteList(Block.Footnotes(listOf(Footnote(4, emptyList(), listOf(picture("wide.jpg"))))), actions()) }
                }
            }
        }
        screen.onNodeWithText("Footnotes").performClick()
        screen.waitUntil(5000) { screen.onAllNodesWithContentDescription("Picture").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a sound from the wiki plays in the page, without leaving it`() {
        page(sound("https://scp-wiki.wdfiles.com/local--files/scp-0000/hum.mp3"))
        screen.onNodeWithText("Hear", substring = true).performFirstLinkClick()
        screen.onNodeWithText("hum.mp3").assertIsDisplayed()
    }

    @Test
    fun `a sound the page has a player for plays in the page`() {
        page(Block.Sound("https://scp-wiki.wdfiles.com/local--files/scp-0000/hum.mp3", "/scp-0000/html/1"))
        screen.onNodeWithText("AUDIO RECORDING").performClick()
        screen.onNodeWithContentDescription("Close").assertIsDisplayed()
    }

    @Test
    fun `a sound from elsewhere plays at once, without asking`() {
        page(sound("https://sounds.example.org/hum.mp3"))
        screen.onNodeWithText("Hear", substring = true).performFirstLinkClick()
        screen.onNodeWithText("hum.mp3").assertIsDisplayed()
        screen.onNodeWithText("EXTERNAL FEED · SOUNDS.EXAMPLE.ORG").assertDoesNotExist()
    }

    @Test
    fun `while a sound is prepared, the loader's bars lift where its line will be`() {
        val url = "https://scp-wiki.wdfiles.com/local--files/scp-0000/hum.mp3"
        // Known to the test's player, and prepared only when told: it stays in its wait.
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(url), ShadowMediaPlayer.MediaInfo(60_000, -1))
        page(sound(url))
        screen.onNodeWithText("Hear", substring = true).performFirstLinkClick()
        screen.mainClock.advanceTimeBy(1_000)
        screen.onNodeWithContentDescription("Loading").assertExists()
        screen.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo(0f, 0f..1f))).assertDoesNotExist()
    }

    @Test
    fun `the handle of a sound can be dragged, and the sound goes there`() {
        val url = "https://scp-wiki.wdfiles.com/local--files/scp-0000/hum.mp3"
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(url), ShadowMediaPlayer.MediaInfo(60_000, 0))
        page(sound(url))
        screen.onNodeWithText("Hear", substring = true).performFirstLinkClick()
        screen.mainClock.advanceTimeBy(1_000)
        screen.onNodeWithContentDescription("Pause").performClick()
        val line = screen.onNodeWithContentDescription("Time line").assertHeightIsAtLeast(44.dp)
        line.performTouchInput { swipe(percentOffset(0.05f, 0.5f), center, durationMillis = 300) }
        // A finger takes a moment to count as dragging, so the handle stops a little before the middle.
        val there = hasText("00:2", substring = true) or hasText("00:3", substring = true)
        screen.onNode(there).assertIsDisplayed()
        screen.onNodeWithContentDescription("Play").performClick()
        screen.mainClock.advanceTimeBy(600)
        screen.onNode(there).assertIsDisplayed()
    }

    @Test
    fun `a sound pauses when the app leaves the screen`() {
        val url = "https://scp-wiki.wdfiles.com/local--files/scp-0000/hum.mp3"
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(url), ShadowMediaPlayer.MediaInfo(60_000, 0))
        page(sound(url))
        screen.onNodeWithText("Hear", substring = true).performFirstLinkClick()
        screen.mainClock.advanceTimeBy(1_000)
        screen.onNodeWithContentDescription("Pause").assertIsDisplayed()
        screen.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        screen.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        screen.mainClock.advanceTimeBy(600)
        screen.onNodeWithContentDescription("Play").assertIsDisplayed()
    }

    @Test
    fun `a video's card says where it plays from, and a tap opens the viewing room`() {
        var opened: Pair<Block.Video, String>? = null
        val video = Block.Video(Block.Video.YOUTUBE, "abcDEF12_-x")
        page(video, onVideo = { v, name -> opened = v to name })
        screen.onNodeWithText("Relayed from outside the archive.").assertIsDisplayed()
        assertTrue(web() == null)
        screen.onNodeWithText("EXTERNAL FEED · YOUTUBE").performClick()
        screen.waitForIdle()
        assertEquals(video to "SCP-0000 · YOUTUBE", opened)
    }

    @Test
    fun `closing the room returns to the same place in the file`() {
        val blocks =
            listOf(*Array(30) { text("Line $it of the report.") }, Block.Video(Block.Video.YOUTUBE, "abcDEF12_-x"), text("After the tape."))
        screen.setContent {
            val nav = rememberNavController()
            RedactedTheme {
                NavHost(nav, startDestination = "file") {
                    composable("file") {
                        ReadingPage(
                            "SCP-0000",
                            ReaderState.Shown(
                                Article("scp-0000", "SCP-0000", "https://scpwiki.com/scp-0000", blocks = blocks),
                            ),
                            ReaderSettings(), {
                            }, {}, {}, {}, {}, {}, onVideo = { _, _ -> nav.navigate("room") },
                        )
                    }
                    composable("room") {
                        FootageScreen(Block.Video.YOUTUBE, "abcDEF12_-x", "SCP-0000 · YOUTUBE", {}) { nav.popBackStack() }
                    }
                }
            }
        }
        screen.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("EXTERNAL FEED · YOUTUBE"))
        val before = screen.onNodeWithText("EXTERNAL FEED · YOUTUBE").getUnclippedBoundsInRoot().top
        screen.onNodeWithText("EXTERNAL FEED · YOUTUBE").performClick()
        screen.onNodeWithText("SCP-0000 · YOUTUBE").assertIsDisplayed()
        screen.onNodeWithContentDescription("Close").performClick()
        screen.waitForIdle()
        assertEquals(before, screen.onNodeWithText("EXTERNAL FEED · YOUTUBE").getUnclippedBoundsInRoot().top)
    }

    @Test
    fun `the card's still grows into the room`() {
        val blocks = listOf(text("Before the tape."), Block.Video(Block.Video.YOUTUBE, "abcDEF12_-x"), text("After the tape."))
        screen.mainClock.autoAdvance = false
        screen.setContent {
            val nav = rememberNavController()
            RedactedTheme {
                GrowingStills {
                    NavHost(nav, startDestination = "file") {
                        composable("file") {
                            StillRoute(this) {
                                ReadingPage(
                                    "SCP-0000",
                                    ReaderState.Shown(
                                        Article("scp-0000", "SCP-0000", "https://scpwiki.com/scp-0000", blocks = blocks),
                                    ),
                                    ReaderSettings(), {
                                    }, {}, {}, {}, {}, {}, onVideo = { _, _ -> nav.navigate("room") },
                                )
                            }
                        }
                        composable("room") {
                            StillRoute(this) {
                                FootageScreen(Block.Video.YOUTUBE, "abcDEF12_-x", "SCP-0000 · YOUTUBE", {}) { nav.popBackStack() }
                            }
                        }
                    }
                }
            }
        }
        screen.mainClock.advanceTimeBy(1_000)
        fun monitors() = screen.onAllNodesWithTag("monitor", useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }
        val card = monitors().single()
        screen.onNodeWithText("EXTERNAL FEED · YOUTUBE").performClick()
        screen.mainClock.advanceTimeBy(100)
        val between = monitors()
        screen.mainClock.advanceTimeBy(2_000)
        val room = monitors().single()
        // Partway, a monitor is wider than the card and narrower than the room: the still is growing from one to the other.
        assertTrue("$card → $between → $room", between.any { it.width > card.width + 1 && it.width < room.width - 1 })
    }
}
