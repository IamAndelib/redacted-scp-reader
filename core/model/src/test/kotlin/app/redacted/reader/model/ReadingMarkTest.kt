package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingMarkTest {
    private fun says(text: String) = Block.Paragraph(listOf(Span.Text(text)))

    private fun fold(vararg inside: Block) = Block.Collapsible("+ Open", "- Close", inside.toList())

    /** Forty paragraphs with words of their own. */
    private val page = (1..40).map { says("Night $it was quiet. The lamp of shelf $it burned until the keeper of row $it came by.") }

    private fun found(mark: ReadingMark?, blocks: List<Block>) = ArticleText(blocks).find(mark!!)

    /** The words at the place, to compare places in different texts. */
    private fun wordsAt(place: FoundPlace, blocks: List<Block>) = ArticleText(blocks).mark(place.path, place.part)!!.words

    @Test
    fun `in the same text it is exactly the same place`() {
        val mark = ArticleText(page).mark(listOf(20), 0.37f)
        assertEquals(FoundPlace(listOf(20), 0.37f, isSameText = true), found(mark, page.toList()))
    }

    @Test
    fun `with other words the build is the same, with other folds it isn't, in a table too`() {
        fun table(vararg cells: Block) = Block.Table(cells.map { listOf(TableCell(listOf(it))) })
        fun isSame(before: Block, after: Block) = found(ArticleText(page + before).mark(listOf(20), 0f), page + after).isSameBuild
        assertEquals(true, isSame(says("The lamp"), says("The stair")))
        assertEquals(true, isSame(table(says("The lamp")), table(says("The stair"), says("The lamp"))))
        assertEquals(false, isSame(table(fold(says("The lamp"))), table(says("The stair"), fold(says("The lamp")))))
        assertEquals(false, isSame(fold(says("The lamp")), Block.Tabs(listOf(Tab("+ Open", listOf(says("The stair")))))))
    }

    @Test
    fun `in a changed text the same words are found, wherever they went`() {
        val mark = ArticleText(page).mark(listOf(20), 0.4f)!!
        for ((change, blocks) in mapOf(
            "more above" to List(7) { says("A new line number $it about something else.") } + page,
            "less above" to page.drop(15),
            "more below" to page + says("The end was moved."),
            "now in a fold" to listOf(says("Before."), fold(*page.toTypedArray())),
            "now in a tab" to listOf(Block.Tabs(listOf(Tab("One", listOf(says("Short."))), Tab("Two", page)))),
            "one long paragraph" to listOf(says(page.plainText())),
        )) {
            val place = found(mark, blocks)
            assertEquals(change, false, place.isSameText)
            assertEquals(change, mark.words, wordsAt(place, blocks))
        }
    }

    @Test
    fun `the way through folds and tabs leads to the block`() {
        val inner = listOf(says("Before."), fold(says("Nothing here."), fold(page[0], page[1])))
        val mark = ArticleText(page).mark(listOf(1), 0f)
        assertEquals(listOf(1, 1, 1), found(mark, inner).path)
        val tabs = listOf(Block.Tabs(listOf(Tab("One", listOf(says("Short."))), Tab("Two", page))))
        assertEquals(listOf(0, 1), found(mark, tabs).path)
    }

    @Test
    fun `words that stand in many places are found nearest to where they were`() {
        val refrain = says("And the lamp went out again, as it always did.")
        val blocks = page.flatMap { listOf(it, refrain) }
        val mark = ArticleText(blocks).mark(listOf(41), 0f)
        val place = found(mark, listOf(says("New.")) + blocks)
        assertEquals(listOf(42), place.path)
    }

    @Test
    fun `half the sentence is enough when the other half was rewritten`() {
        val mark = ArticleText(page).mark(listOf(20), 0f)!!
        for (rewritten in listOf(
            "Night 21 was quiet. The lamp of shelf 21 went out, and nobody saw who had done it.",
            "Nothing at all was heard. Row by row, the lamp of shelf 21 burned until the keeper of row 21 came by.",
        )) {
            assertEquals(rewritten, listOf(20), found(mark, page.take(20) + says(rewritten) + page.drop(21)).path)
        }
    }

    @Test
    fun `when the words are gone it is as far into the text as before`() {
        val mark = ArticleText(page).mark(listOf(20), 0f)
        val other = (1..80).map { says("Something else entirely, about boat $it and its long way home.") }
        assertEquals(40f, found(mark, other).path.single().toFloat(), 2f)
    }

    @Test
    fun `at a picture the words after it count`() {
        val picture = Block.Image("https://example.org/a.jpg")
        val blocks = page.take(5) + picture + page.drop(5)
        val mark = ArticleText(blocks).mark(listOf(5), 0.5f)
        assertEquals(FoundPlace(listOf(5), 0.5f, isSameText = true), found(mark, blocks))
        assertEquals(page[5].plainText().take(20), wordsAt(found(mark, page), page).take(20))
    }

    @Test
    fun `nothing to find is no reason to fail`() {
        assertNull(ArticleText(emptyList()).mark(listOf(0), 0f))
        assertNull(ArticleText(page).mark(listOf(99), 0f))
        val mark = ArticleText(page).mark(listOf(39), 1f)
        assertEquals(emptyList<Int>(), found(mark, emptyList()).path)
        assertEquals(listOf(0), found(mark, listOf(Block.Divider)).path)
        assertNotEquals("", ArticleText(page).mark(listOf(39), 1f)?.words)
    }

    @Test
    fun `it is saved and read again`() {
        val mark = ArticleText(page).mark(listOf(20), 0.25f, listOf("1.2", "tab:3=1"))!!
        assertEquals(mark, ReadingMark.fromJson(mark.toJson()))
        for (broken in listOf("", "{", "[]", mark.toJson().dropLast(9))) assertNull(broken, ReadingMark.fromJson(broken))
    }
}
