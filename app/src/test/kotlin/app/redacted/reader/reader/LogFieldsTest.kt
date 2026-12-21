package app.redacted.reader.reader

import app.redacted.reader.model.LogField
import app.redacted.reader.model.Span
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which speaker a field of a log's head names, so it can take that speaker's color. The names are made up. */
class LogFieldsTest {
    private val speakers = listOf("Dr. Vale", "J.R. Moss")

    private fun field(label: String, value: String) = LogField(label, listOf(Span.Text(value)))

    @Test
    fun `a role names its speaker, however the page writes the name`() {
        assertEquals(0, field("Interviewer", "Doctor Ann Vale").speakerIn(speakers))
        assertEquals(1, field("Interviewed", "Junior Researcher J.R. Moss").speakerIn(speakers))
        assertEquals(1, field("Subject", "moss").speakerIn(speakers))
    }

    @Test
    fun `a field that isn't a role keeps the log's color, even when it mentions a speaker`() {
        assertEquals(null, field("Foreword", "Taken after Dr. Vale's leave.").speakerIn(speakers))
        assertEquals(null, field("Date", "12/03/2001").speakerIn(speakers))
    }

    @Test
    fun `a role naming no speaker, or several, keeps the log's color`() {
        assertEquals(null, field("Interviewer", "Dr. Okafor").speakerIn(speakers))
        assertEquals(null, field("Participants", "Dr. Vale and J.R. Moss").speakerIn(speakers))
    }
}
