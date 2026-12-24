package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PagesTest {
    private fun words(count: Int) = Block.Paragraph(listOf(Span.Text("lamp ".repeat(count))))

    private val inner = Block.Tabs(listOf(Tab("C", listOf(words(10))), Tab("D", listOf(words(20)))))
    private val tabs = Block.Tabs(listOf(Tab("A", listOf(words(30))), Tab("B", listOf(words(40), inner))))
    private val article = listOf(words(100), tabs, words(100))

    @Test
    fun `every tab is a page, also inside another and in a quote`() {
        assertEquals(listOf(listOf(1, 0) to 30, listOf(1, 1) to 70, listOf(1, 1, 1, 0) to 10, listOf(1, 1, 1, 1) to 20), tabPages(article).map { it.path to it.words })
        assertEquals(listOf(listOf(0, 0, 0), listOf(0, 0, 1)), tabPages(listOf(Block.Quote(listOf(inner)))).map { it.path })
    }

    @Test
    fun `lists side by side and what lies in a fold are no pages`() {
        assertEquals(emptyList<TabPage>(), tabPages(listOf(inner.copy(columns = true), Block.Collapsible("+", "-", listOf(inner)))))
    }

    @Test
    fun `a page in one that wasn't opened isn't counted twice`() {
        assertEquals(listOf(listOf(1, 1)), tabPages(article).unopened { it == listOf(1, 0) }.map { it.path })
        assertEquals(listOf(listOf(1, 1, 1, 1)), tabPages(article).unopened { it != listOf(1, 1, 1, 1) }.map { it.path })
    }

    @Test
    fun `what was never opened isn't read, even at the end`() {
        val before = wordsBefore(article)
        val left = tabPages(article).unopened { it == listOf(1, 0) }
        assertEquals(1f, readShare(before, emptyList(), before.lastIndex, 0f), 0.001f)
        assertEquals(230f / 300f, readShare(before, left, before.lastIndex, 0f), 0.001f)
        assertEquals(115f / 300f, readShare(before, left, 1, 0.5f), 0.001f)
    }
}
