package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldLookTest {
    @Test
    fun `labels that warn`() {
        listOf(
            "< DO NOT ACCESS WITHOUT PROPER MEMETIC INOCULATION >",
            "+ Warning: cognitohazard",
            "Level 4 clearance required",
            "+ RESTRICTED",
            "Classified material",
            "[ACCESS FILE]",
            "Infohazard ahead",
            "Authorised personnel only",
        ).forEach { assertTrue(it, isWarning(it)) }
    }

    @Test
    fun `labels that don't`() {
        listOf("+ Interview log", "Show more", "Experiment Log 233", "Author’s addendum", "Addendum 6019-A", "Accessories").forEach {
            assertFalse(it, isWarning(it))
        }
    }

    @Test
    fun `the label loses the sign the page put in front of it`() {
        assertEquals("Interview log", foldTitle("+ Interview log"))
        assertEquals("Interview log", foldTitle("- Interview log"))
        assertEquals("Hide", foldTitle("[-] Hide"))
        assertEquals("Open", foldTitle("▸ Open"))
        assertEquals("< DO NOT ACCESS >", foldTitle("< DO NOT ACCESS >"))
        assertEquals("+", foldTitle("+"))
    }

    @Test
    fun `what a fold holds`() {
        val words = Block.Paragraph(listOf(Span.Text("one two three")))
        val picture = Block.Image("a.png")
        val table = Block.Table(listOf(listOf(TableCell(listOf(Block.Paragraph(listOf(Span.Text("four"))))))))
        assertEquals(FoldContents(words = 4, pictures = 1, tables = 1), foldContents(listOf(words, picture, Block.Quote(listOf(table)))))
        assertEquals(FoldContents(words = 3), foldContents(listOf(words)))
    }

    @Test
    fun `tables shown as lists side by side are not counted as tables`() {
        val small = Block.Table(listOf(listOf(TableCell(listOf(Block.Paragraph(listOf(Span.Text("Lamp"))))))))
        val tabs = Block.Tabs(listOf(Tab("Files", listOf(small)), Tab("Tales", listOf(small))), columns = true)
        assertEquals(0, foldContents(listOf(tabs)).tables)
        assertEquals(2, foldContents(listOf(tabs.copy(columns = false))).tables)
    }
}
