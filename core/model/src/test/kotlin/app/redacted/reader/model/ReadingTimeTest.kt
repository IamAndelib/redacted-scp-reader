package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingTimeTest {
    private fun words(count: Int) = Block.Paragraph(listOf(Span.Text("word ".repeat(count))))

    @Test
    fun `240 words take a minute`() {
        assertEquals(1, minutes(listOf(words(240))))
        assertEquals(10, minutes(List(10) { words(240) }))
    }

    @Test
    fun `an empty file takes a minute`() = assertEquals(1, minutes(emptyList()))

    @Test
    fun `counts words in folds, lists, quotes, tables and notes`() = assertEquals(
        6,
        minutes(
            listOf(
                Block.Collapsible("Open", "Close", listOf(words(240))),
                Block.ListBlock(ordered = false, listOf(listOf(words(240)))),
                Block.Quote(listOf(words(240))),
                Block.Table(listOf(listOf(TableCell(listOf(words(240)))))),
                Block.Tabs(listOf(Tab("One", listOf(words(240))))),
                Block.Footnotes(listOf(Footnote(1, words(240).spans))),
            ),
        ),
    )

    @Test
    fun `a section takes as long as it is to the next one, also inside a fold or a tab`() {
        fun named(name: String) = Block.Heading(2, listOf(Span.Text(name)))
        val blocks = listOf(
            words(480),
            named("One"),
            words(720),
            Block.Collapsible("+ Interview", "- Close", listOf(words(240), named("Two"), words(480))),
            Block.Tabs(listOf(Tab("Addendum", listOf(words(960))), Tab("More", listOf(words(240), named("Three"), words(1200))))),
        )
        val sections = outline(blocks)
        assertEquals(listOf("One", "Interview", "Two", "Addendum", "Three"), sections.map { it.title })
        assertEquals(listOf(3, 1, 2, 5, 5), sectionMinutes(blocks, sections))
    }

    @Test
    fun `any space parts words`() = assertEquals(listOf(0, 4), wordsBefore(listOf(Block.Paragraph(listOf(Span.Text(" one  two\n\u00A0three\tfour "))))))

    @Test
    fun `how far the reader is counts words, not blocks`() {
        assertEquals(listOf(0, 10, 10, 1010, 1015), wordsBefore(listOf(words(10), Block.Divider, words(1000), words(5))))
    }
}
