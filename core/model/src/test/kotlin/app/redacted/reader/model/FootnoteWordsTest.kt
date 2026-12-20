package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Test

class FootnoteWordsTest {
    @Test
    fun `the words a note belongs to reach back to the last mark`() {
        assertEquals("the lamp hums", footnoteWords("At night, the lamp hums"))
        assertEquals("It hums", footnoteWords("Nothing. It hums."))
        assertEquals("the ██████ hums", footnoteWords("One: the ██████ hums"))
    }

    @Test
    fun `at most five words, the rest is cut`() {
        assertEquals("…reported a smell of rain", footnoteWords("During testing one guard reported a smell of rain"))
    }

    @Test
    fun `nothing before the number gives nothing`() {
        assertEquals("", footnoteWords(""))
        assertEquals("", footnoteWords("  "))
        assertEquals("Done", footnoteWords("Done. "))
    }

    @Test
    fun `a new line is a mark too`() {
        assertEquals("Second line", footnoteWords("First line\nSecond line"))
    }
}
