package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MinutesLeftTest {
    private fun words(count: Int) = Block.Paragraph(listOf(Span.Text("word ".repeat(count))))

    @Test
    fun `counts what is left from each block on`() {
        val blocks = listOf(words(2400), Block.Divider, words(1200), words(10))
        assertEquals(blocks.indices.map { minutes(blocks.drop(it)) } + 1, minutesLeft(blocks))
        assertEquals(listOf(15, 5, 5, 1, 1), minutesLeft(blocks))
        assertEquals(listOf(1), minutesLeft(emptyList()))
    }
}
