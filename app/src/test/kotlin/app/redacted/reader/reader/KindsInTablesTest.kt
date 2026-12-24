package app.redacted.reader.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import app.redacted.reader.ScreenTest
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Acs
import app.redacted.reader.model.Block
import app.redacted.reader.model.DisruptionClass
import app.redacted.reader.model.Footnote
import app.redacted.reader.model.LogLine
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.RiskClass
import app.redacted.reader.model.Tab
import app.redacted.reader.model.TableCell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Authors put anything into a table, and a table asks its cells how large they would like to be before it draws them. */
class KindsInTablesTest : ScreenTest() {
    private val pictures by lazy { MadeUpPictures(screen.activity) }
    private val lamp = text("The lamp is out.")

    private val kinds: List<Block> = listOf(
        Block.Heading(2, words("Lamp")),
        lamp,
        picture("wide.jpg"),
        picture("wide.jpg").copy(obscured = true),
        Block.Compare(picture("wide.jpg"), picture("huge.jpg")),
        Block.PictureRow(listOf(picture("wide.jpg"), picture("huge.jpg"))),
        Block.Quote(listOf(lamp)),
        Block.ListBlock(true, listOf(listOf(lamp))),
        Block.Table(listOf(listOf(TableCell(listOf(lamp))))),
        Block.Collapsible("Open", "Close", listOf(lamp)),
        loginForm,
        locked,
        Block.Notice(words("BY ORDER OF THE SHED"), listOf(lamp)),
        Block.ClassBar(Acs(ObjectClass.EUCLID, 2, null, DisruptionClass.VLAM, RiskClass.CAUTION)),
        Block.Tabs(listOf(Tab("One", listOf(lamp)), Tab("Two", listOf(lamp)))),
        Block.Divider,
        Block.Contents,
        Block.Code("lamp = off"),
        Block.Footnotes(listOf(Footnote(1, words("A moth.")))),
        Block.Video(Block.Video.YOUTUBE, "abc"),
        Block.Sound("https://scp-wiki.wdfiles.com/local--files/scp-0000/hum.mp3", "https://scp-wiki.wikidot.com/scp-0000/html/1-2"),
        Block.Footage("https://scp-wiki.wdfiles.com/local--files/scp-0000/lamp.mp4"),
        Block.Framed(listOf(lamp)),
        Block.Live("https://scp-wiki.wikidot.com/scp-0000/html/1-2"),
        Block.Clipping(words("THE DAILY MOTH"), body = listOf(lamp)),
        Block.Log(lines = listOf(LogLine.Said("Keeper", words("Lit?")))),
        Block.Part(2, 3),
        Block.Unsupported("<p>lamp</p>", "lamp"),
    )

    @Test
    fun `every kind there is stands in this test`() {
        val all = Block::class.java.declaredClasses.filter { Block::class.java.isAssignableFrom(it) }.map { it.simpleName }.toSet()
        assertEquals(all, kinds.map { it.javaClass.simpleName }.toSet())
    }

    @Test
    fun `every kind can stand in a cell, and in a part that is as high as what it holds`() {
        var at by mutableIntStateOf(0)
        screen.setContent {
            RedactedTheme {
                WithPictures(pictures) {
                    Column(Modifier.width(360.dp).verticalScroll(rememberScrollState())) {
                        key(at) {
                            val kind = kinds[at]
                            TableView(Block.Table(listOf(listOf(TableCell(listOf(lamp)), TableCell(listOf(lamp, kind, lamp))))), actions())
                            Column(Modifier.height(IntrinsicSize.Max)) { BlockView(kind, actions()) }
                            Column(Modifier.width(IntrinsicSize.Min)) { BlockView(kind, actions()) }
                        }
                    }
                }
            }
        }
        kinds.forEachIndexed { i, kind ->
            val shown = runCatching {
                at = i
                screen.waitForIdle()
            }
            // The screen is gone after the first fault, so that one is told at once.
            assertNull("${kind.javaClass.simpleName}: ${shown.exceptionOrNull()?.message}", shown.exceptionOrNull())
        }
    }

    @Test
    fun `sets of pictures get as much room in a table as a picture does`() {
        fun widths(kind: Block) = Block.Table(listOf(listOf(TableCell(listOf(kind)), TableCell(listOf(text("lamp ".repeat(60)))))))
        screen.setContent {
            RedactedTheme {
                WithPictures(pictures) {
                    Column(Modifier.width(360.dp).verticalScroll(rememberScrollState())) {
                        TableView(widths(Block.Compare(picture("wide.jpg"), picture("huge.jpg"))), actions())
                        TableView(widths(Block.PictureRow(listOf(picture("wide.jpg"), picture("huge.jpg")))), actions())
                    }
                }
            }
        }
        listOf("compare", "row").forEach { tag ->
            val room = screen.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().size.width / screen.density.density
            assertTrue("$tag $room", room >= 72)
        }
    }
}
