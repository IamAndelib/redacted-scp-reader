package app.redacted.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import app.redacted.reader.archive.ArchiveActions
import app.redacted.reader.archive.ArchivePage
import app.redacted.reader.archive.SeriesPage
import app.redacted.reader.archive.madeUpStacks
import app.redacted.reader.data.ArchiveView
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Acs
import app.redacted.reader.model.Block
import app.redacted.reader.model.DisruptionClass
import app.redacted.reader.model.Footnote
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.ReaderTheme
import app.redacted.reader.model.RiskClass
import app.redacted.reader.model.Span
import app.redacted.reader.model.Tab
import app.redacted.reader.model.TableCell
import app.redacted.reader.model.plainText
import app.redacted.reader.reader.Lamp
import app.redacted.reader.reader.OpeningScreen
import app.redacted.reader.reader.ProblemKind
import app.redacted.reader.reader.ReaderState
import app.redacted.reader.reader.ReadingPage
import app.redacted.reader.reader.Resume
import app.redacted.reader.record.LogPage
import app.redacted.reader.record.Today
import app.redacted.reader.record.madeUpRecord
import app.redacted.reader.site.SitePage
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Everything that is written or can be tapped stands out from what is behind it: text at least 4.5 to 1, the rest at
 * least 3 to 1, as WCAG asks. Checked in the app's light and dark colors and on every page color.
 */
class LegibilityTest : ScreenTest() {
    private val shown = SemanticsMatcher("written or tappable") {
        SemanticsProperties.Text in it.config || SemanticsActions.OnClick in it.config
    }

    private val page = Lamp.copy(
        acs = Acs(ObjectClass.EUCLID, 2, null, DisruptionClass.VLAM, RiskClass.CAUTION),
        blocks =
        Lamp.blocks +
            Block.Paragraph(listOf(Span.Text("See "), Span.Link("/scp-174", listOf(Span.Text("the next file"))), Span.Text(". "))) +
            Block.Quote(listOf(Block.Paragraph(listOf(Span.Text("It hums when nobody listens."), Span.FootnoteRef(1))))) +
            Block.Footnotes(listOf(Footnote(1, listOf(Span.Text("Only at night."))))) +
            Block.Tabs(listOf(Tab("Log", listOf(Block.Paragraph(listOf(Span.Text("It hums."))))), Tab("Notes", emptyList()))) +
            Block.Code("hum()") +
            Block.Table(
                listOf(
                    listOf(TableCell(listOf(Block.Paragraph(listOf(Span.Text("Test")))), header = true)),
                    listOf(TableCell(listOf(Block.Paragraph(listOf(Span.Link("/scp-0001", listOf(Span.Text("B-1")))))))),
                ),
            ),
    )

    private fun contrast(a: Color, b: Color): Float {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }

    /** What is wrong on the screen as it is now. */
    private fun problems(scene: String, labels: Float): List<String> {
        val root = screen.onRoot().getBoundsInRoot()
        val all = screen.onAllNodes(shown)
        return all.fetchSemanticsNodes().indices.mapNotNull { i ->
            val node = all[i]
            val semantics = node.fetchSemanticsNode()
            val box = node.getBoundsInRoot()
            if (box.right - box.left < 2.dp || box.bottom - box.top < 2.dp || box.left < root.left || box.top < root.top ||
                box.right > root.right ||
                box.bottom > root.bottom
            ) {
                return@mapNotNull null
            }
            // Partly scrolled out of sight: what shows may be only an edge. The walk down the page shows it whole elsewhere.
            val density = semantics.layoutInfo.density.density
            if ((box.bottom - box.top).value * density < semantics.size.height - 1 ||
                (box.right - box.left).value * density < semantics.size.width - 1
            ) {
                return@mapNotNull null
            }
            val pixels = node.captureToImage().toPixelMap()
            val colors = HashMap<Int, Int>()
            for (x in 0 until pixels.width) for (y in 0 until pixels.height) colors.merge(pixels[x, y].hashCode(), 1, Int::plus)
            val behind = (0 until pixels.width).asSequence().flatMap { x -> (0 until pixels.height).asSequence().map { y -> pixels[x, y] } }
                .maxBy { colors[it.hashCode()] ?: 0 }
            var most = 1f
            for (x in 0 until pixels.width) for (y in 0 until pixels.height) most = maxOf(most, contrast(behind, pixels[x, y]))
            val text = semantics.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ")
            val name = text ?: semantics.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ") ?: "a button"
            val needed = if (text == null) {
                3f
            } else if (text.isSentence()) {
                4.5f
            } else {
                labels
            }
            if (most < needed) "$scene: \"${name.take(40)}\" only %.1f to 1".format(most) else null
        }
    }

    /** What the file itself says. */
    private val written = page.blocks.flatMap { if (it is Block.Quote) it.blocks else listOf(it) }
        .filterIsInstance<Block.Paragraph>().map { it.spans.plainText() }

    /** A sentence of the file: not a label of the app, nor a heading, which looks like one. */
    private fun String.isSentence() = '.' in this && written.any { take(12) in it }

    private fun check(vararg scenes: Pair<String, @Composable () -> Unit>, labels: Float = 4.5f, then: (String) -> List<String> = { emptyList() }) {
        var now by mutableStateOf(scenes.first().second)
        screen.setContent { key(now) { now() } }
        val found = scenes.flatMap { (scene, content) ->
            screen.runOnUiThread { now = content }
            screen.waitForIdle()
            problems(scene, labels) + then(scene)
        }
        assertTrue(found.joinToString("\n"), found.isEmpty())
    }

    @Test
    fun `the opening can be read in light and dark`() = check(
        *listOf(true, false).flatMap { dark ->
            val mode = if (dark) "dark" else "light"
            listOf<Pair<String, @Composable () -> Unit>>(
                "site, $mode" to { RedactedTheme(dark = dark) { SitePage(madeUpRecord(), {}, {}, {}, { _, _ -> }) } },
                "log, $mode" to { RedactedTheme(dark = dark) { LogPage(madeUpRecord(), Today, { _, _ -> }, {}) } },
                "archive, $mode" to { RedactedTheme(dark = dark) { ArchivePage(madeUpStacks("scp-006"), ArchiveView.FOLDERS, ArchiveActions()) } },
                "series, $mode" to { RedactedTheme(dark = dark) { SeriesPage(0, madeUpStacks("scp-006"), ArchiveView.LIST, ArchiveActions()) } },
                "summary, $mode" to { RedactedTheme(dark = dark) { Opening(ReaderState.Shown(page)) } },
                "started, $mode" to { RedactedTheme(dark = dark) { Opening(ReaderState.Shown(page, Resume(listOf(1), 0f, emptyList(), 4), revised = true)) } },
                "no internet, $mode" to { RedactedTheme(dark = dark) { Opening(ReaderState.Problem(ProblemKind.OFFLINE)) } },
                "not found, $mode" to { RedactedTheme(dark = dark) { Opening(ReaderState.Problem(ProblemKind.NOT_FOUND)) } },
            )
        }.toTypedArray(),
    )

    @Test
    fun `the page can be read in every color, all the way down`() = checkPages(ReaderSettings())

    /**
     * The warmest is the reader's own choice for the night: the file's sentences stay as clear as ever, labels may fade to 3 to 1.
     * Darkness has no such test: it dims words and ground alike, for a dark room, which the ratio doesn't know.
     */
    @Test
    fun `the page can be read in every color at its warmest`() = checkPages(ReaderSettings(warmth = ReaderSettings.WARMTH.last), labels = 3f)

    private fun checkPages(settings: ReaderSettings, labels: Float = 4.5f) = check(
        *(listOf<ReaderTheme?>(null) + ReaderTheme.entries).flatMap { theme ->
            listOf(true, false).filter { theme == null || it }.map { dark ->
                "page ${theme ?: if (dark) "app dark" else "app light"}" to @Composable {
                    RedactedTheme(dark = dark) {
                        ReadingPage("SCP-173", ReaderState.Shown(page), settings.copy(theme = theme), {}, {}, {}, {}, {}, {})
                    }
                }
            }
        }.toTypedArray(),
        labels = labels,
        then = { scene ->
            // Every block comes to the top once, so each is seen whole at least once.
            (1..page.blocks.size + 1).flatMap { index ->
                screen.onNodeWithTag("article").performScrollToIndex(index)
                screen.waitForIdle()
                problems("$scene, at block $index", labels)
            }.distinct()
        },
    )

    @Composable
    private fun Opening(state: ReaderState) = AnimatedVisibility(true, enter = EnterTransition.None, exit = ExitTransition.None) {
        OpeningScreen("scp-173", state, transition, {}, {}, {})
    }
}
