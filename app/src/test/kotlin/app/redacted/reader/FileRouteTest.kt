package app.redacted.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class FileRouteTest {
    @Test
    fun `001 leads to its list from everywhere, any other file to itself`() {
        assertEquals(NumberOne, fileOf("scp-001", null))
        assertEquals(NumberOne, reading("scp-001"))
        assertEquals(ReadFile("scp-002", summary = true), fileOf("scp-002", null))
        assertEquals(ReadFile("lamp-duty"), reading("lamp-duty"))
    }
}
