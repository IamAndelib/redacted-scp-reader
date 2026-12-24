package app.redacted.reader.reader

import app.redacted.reader.data.PagesOpened
import app.redacted.reader.data.Progress
import app.redacted.reader.model.Article
import app.redacted.reader.model.ArticleFlag
import app.redacted.reader.model.Block
import app.redacted.reader.model.Span
import app.redacted.reader.model.Tab
import app.redacted.reader.model.TableCell
import app.redacted.reader.query.FakeRecord
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingProgressTest {
    private val record = FakeRecord()
    private val blocks = (1..60).flatMap { n ->
        val heading = if (n % 20 == 1) listOf(Block.Heading(2, listOf(Span.Text("Part $n")))) else emptyList()
        heading + Block.Paragraph(listOf(Span.Text("Night $n was quiet. " + "The keeper of row $n came by with a lamp. ".repeat(4))))
    }

    private fun article(blocks: List<Block> = this.blocks) = Article("scp-173", "SCP-173", "https://scpwiki.com/scp-173", blocks = blocks)

    private suspend fun opened(blocks: List<Block> = this.blocks) = ReadingProgress(record, Background(), "scp-173").also {
        record.open("scp-173", null)
        it.resume(article(blocks))
    }

    private suspend fun resume(blocks: List<Block> = this.blocks) = ReadingProgress(record, Background(), "scp-173").resume(article(blocks))

    private fun at(vararg path: Int, part: Float = 0.5f, end: Boolean = false, folds: List<String> = emptyList()) = ReachedPlace(path.toList(), part, folds, end)

    private val progress get() = record.log.value.single().progress

    @Test
    fun `a file that was started goes on where it was left, with its folds`() = runTest {
        assertNull(resume())
        opened().reached(at(30, folds = listOf("30")))
        assertEquals(Resume(listOf(30), 0.5f, listOf("30"), progress!!.minutesLeft), resume())
        assertEquals("Part 21", progress?.section)
        assertEquals(45, progress?.percent)
    }

    @Test
    fun `opened and not read on, nothing was started`() = runTest {
        opened().run {
            reached(at(part = 0f))
            reached(at(0, part = 0f))
        }
        assertNull(progress)
        assertNull(resume())
    }

    @Test
    fun `a look at the top doesn't lose the place`() = runTest {
        opened().run {
            reached(at(30))
            reached(at(part = 0f))
        }
        assertEquals(listOf(30), resume()?.path)
    }

    @Test
    fun `at the end it is finished, and stays so for who looks back a little`() = runTest {
        val reading = opened()
        reading.reached(at(61, end = true))
        reading.reached(at(60))
        assertEquals(Progress.Finished, progress)
        assertNull(resume())
        // Back to the middle: they read it again.
        reading.reached(at(20))
        assertEquals(listOf(20), resume()?.path)
    }

    @Test
    fun `with pages left behind its tabs a file isn't finished at the end, until all were opened`() = runTest {
        val tabs = Block.Tabs(listOf("Lamps", "Rooms", "Staff").map { Tab(it, blocks.take(10)) })
        val reading = opened(blocks.take(10) + tabs)
        reading.reached(at(10, 0, part = 0.9f, end = true, folds = listOf("seen:10.0")))
        assertEquals(PagesOpened(1, 3), progress?.pages)
        assertEquals(50, progress?.percent)
        assertEquals(listOf("seen:10.0"), resume(blocks.take(10) + tabs)?.folds)
        reading.reached(at(10, 2, part = 0.9f, end = true, folds = listOf("seen:10.0", "seen:10.1", "seen:10.2")))
        assertEquals(Progress.Finished, progress)
    }

    private val twoPages = Block.Tabs(listOf(Tab("Lamps", blocks.take(2)), Tab("Plan", emptyList())))

    @Test
    fun `a page without words counts as well`() = runTest {
        opened(blocks.take(5) + twoPages).reached(at(5, 0, part = 0.9f, end = true, folds = listOf("seen:5.0")))
        assertEquals(PagesOpened(1, 2), progress?.pages)
        assertEquals(false, progress?.isFinished)
    }

    @Test
    fun `a short file whose head is still on top at its end says so too`() = runTest {
        opened(listOf(twoPages)).reached(at(part = 0f, end = true, folds = listOf("seen:0.0")))
        assertEquals(PagesOpened(1, 2), progress?.pages)
    }

    @Test
    fun `who was at the end already finishes with the last page, once they are past it`() = runTest {
        val page = blocks.take(5) + twoPages + blocks.takeLast(30)
        val all = listOf("seen:5.0", "seen:5.1")
        val reading = opened(page)
        reading.reached(at(35, end = true, folds = all.take(1)))
        reading.reached(at(5, 1, part = 0.1f, folds = all))
        assertEquals(PagesOpened(2, 2), progress?.pages)
        reading.reached(at(8, folds = all))
        assertEquals(Progress.Finished, progress)
        // Read again, it is unfinished like any other.
        reading.reached(at(5, 0, folds = all))
        reading.reached(at(8, folds = all))
        assertNull(progress?.pages)
    }

    @Test
    fun `the end of a file with a part missing is not its end`() = runTest {
        val reading = ReadingProgress(record, Background(), "scp-173")
        record.open("scp-173", null)
        reading.resume(article().copy(flags = setOf(ArticleFlag.PARTIAL)))
        reading.reached(at(61, end = true))
        assertEquals(listOf(61), resume()?.path)
    }

    @Test
    fun `a file that fits on the screen is read at once`() = runTest {
        opened(blocks.take(2)).reached(at(part = 0f, end = true))
        assertEquals(Progress.Finished, progress)
    }

    @Test
    fun `when only a list of the wiki's changed, the opened pages and folds are still known`() = runTest {
        fun page(vararg others: String) = listOf(
            Block.Tabs(listOf("Lamps", "Rooms", "Staff").map { Tab(it, listOf(text("In $it nobody had touched the switch."))) }),
            Block.Collapsible("+ More", "- Less", listOf(Block.Table(others.map { listOf(TableCell(listOf(text(it)))) }))),
        )
        val folds = listOf("1", "tab:0=1", "seen:0.0", "seen:0.1")
        opened(page("The Door", "The Stair")).reached(at(0, 1, folds = folds))
        assertEquals(folds.toSet() + "0", resume(page("The Stair", "The Door", "The Well"))?.folds?.toSet())
    }

    @Test
    fun `in a changed file the folds around the place are open, no others`() = runTest {
        opened().reached(at(30, part = 0f, folds = listOf("30")))
        val changed = listOf(blocks[0], Block.Collapsible("+ Open", "- Close", blocks))
        assertEquals(listOf(1, 30), resume(changed)?.path)
        assertEquals(foldsAround(listOf(1, 30)), resume(changed)?.folds)
    }

    @Test
    fun `a short file stays finished too for who looks back a little`() = runTest {
        val short = blocks.take(16)
        val reading = opened(short)
        reading.reached(at(12, end = true))
        reading.reached(at(8))
        assertEquals(Progress.Finished, progress)
        reading.reached(at(2))
        assertEquals(listOf(2), resume(short)?.path)
    }
}
