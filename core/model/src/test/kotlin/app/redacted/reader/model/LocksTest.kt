package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** What a part of the page behind a passcode gives away before it is open. */
class LocksTest {
    private fun marked(words: String, number: Int) = Block.Paragraph(listOf(Span.Bold(listOf(Span.Text(words), Span.FootnoteRef(number))), Span.Text(" Words.")))

    private val picture = Block.Image("https://scp-wiki.wdfiles.com/lamp.jpg")
    private val locked = Block.Collapsible("", "", listOf(marked("Addendum:", 2), picture), passcode = Passcode("LAMP"))
    private val notes = Block.Footnotes((1..3).map { Footnote(it, listOf(Span.Text("Note $it."))) })
    private val page = listOf(marked("Description:", 1), locked, notes)

    @Test
    fun `a closed lock shows neither its sections nor its pictures`() {
        val seen = page.beforeLocks { false }
        assertEquals(listOf("Description"), outline(seen).map { it.title })
        assertEquals(emptyList<Block.Image>(), pictures(seen))
        // Whatever comes after it keeps its place.
        assertEquals(page.size, seen.size)
    }

    @Test
    fun `an open lock shows them`() {
        assertEquals(page, page.beforeLocks { it == listOf(1) })
    }

    @Test
    fun `the notes of a closed lock are locked, one that has its number outside as well is not`() {
        assertEquals(setOf(2), page.lockedNotes { false })
        assertEquals(emptySet<Int>(), page.lockedNotes { true })
        assertEquals(emptySet<Int>(), (page + marked("Again", 2)).lockedNotes { false })
    }

    @Test
    fun `a note counts wherever its number stands in the locked part`() {
        val cell = Block.Table(listOf(listOf(TableCell(listOf(marked("Lamp", 3))))))
        val log = Block.Log(lines = listOf(LogLine.Said("Dr. Vale", listOf(Span.FootnoteRef(4)))))
        val inside = Block.Collapsible("", "", listOf(cell, log), passcode = Passcode(null))
        assertEquals(setOf(3, 4), listOf(inside).lockedNotes { false })
    }

    @Test
    fun `a lock in a tab or another fold is found by the way to it`() {
        val tabs = Block.Tabs(listOf(Tab("One", emptyList()), Tab("Two", listOf(locked))))
        val fold = Block.Collapsible("Open", "Close", listOf(tabs))
        assertEquals(setOf(2), listOf(fold).lockedNotes { it == listOf(0) })
        assertEquals(emptySet<Int>(), listOf(fold).lockedNotes { it == listOf(0, 0, 1, 0) })
    }

    @Test
    fun `other folds hide nothing of what the page names`() {
        val fold = locked.copy(passcode = null)
        assertEquals(listOf(fold), listOf(fold).beforeLocks { false })
    }

    @Test
    fun `a lock is closed wherever it stands`() {
        val holders = listOf(
            listOf(0, 0) to Block.Quote(listOf(locked)),
            listOf(0, 0) to Block.Notice(emptyList(), listOf(locked)),
            listOf(0, 0) to Block.Framed(listOf(locked)),
            listOf(0, 0) to Block.Clipping(listOf(Span.Text("The Lamp")), body = listOf(locked)),
            listOf(0, 1, 0) to Block.ListBlock(false, listOf(emptyList(), listOf(locked))),
            // The third cell of the table, counted through its rows.
            listOf(0, 2, 0) to Block.Table(listOf(listOf(TableCell(emptyList()), TableCell(emptyList())), listOf(TableCell(listOf(locked))))),
        )
        holders.forEach { (path, holder) ->
            val page = listOf(holder)
            assertEquals("$holder", emptyList<Block.Image>(), pictures(page.beforeLocks { false }))
            assertEquals("$holder", page, page.beforeLocks { it == path })
            assertEquals("$holder", setOf(2), page.lockedNotes { false })
        }
    }

    @Test
    fun `a fold doesn't count what a lock in it hides`() {
        assertEquals(FoldContents(words = 2), foldContents(listOf(marked("Lamp", 1), locked)))
    }
}
