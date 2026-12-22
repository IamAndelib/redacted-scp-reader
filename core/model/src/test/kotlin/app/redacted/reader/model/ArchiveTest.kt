package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ArchiveTest {
    @Test
    fun `a series holds a thousand numbers and the first begins at 1`() {
        assertEquals(1..999, numbersIn(0))
        assertEquals(1000..1999, numbersIn(1))
        assertEquals(9000..9999, numbersIn(SERIES - 1))
    }

    @Test
    fun `a number knows its series`() {
        assertEquals(listOf(0, 0, 1, 9), listOf(1, 999, 1000, 9999).map(::seriesOf))
    }

    @Test
    fun `a series has ten hundreds`() {
        assertEquals(listOf(1..99, 100..199, 200..299), hundredsIn(0).take(3))
        assertEquals(List(10) { 6000 + it * 100..6099 + it * 100 }, hundredsIn(6))
    }

    @Test
    fun `a number has three digits at least`() {
        assertEquals(listOf("002", "087", "173", "5822"), listOf(2, 87, 173, 5822).map(::numberText))
        assertEquals("scp-002", slugOf(2))
    }
}
