package app.redacted.reader.original

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageNotesTest {
    @Test
    fun `the page's footnote numbers lead to the app, carrying their note`() {
        assertTrue(NOTE_LINKS, NOTE_LINKS.contains("a.footnoteref"))
        assertTrue(NOTE_LINKS, NOTE_LINKS.contains("removeAttribute('onclick')"))
        assertTrue(NOTE_LINKS, NOTE_LINKS.contains("'redacted://footnote/'"))
    }

    @Test
    fun `an address from a footnote number gives the number and the note`() {
        assertEquals(
            PageNote(2, "A made-up note, with words & signs."),
            pageNote("redacted://footnote/2?t=A%20made-up%20note%2C%20with%20words%20%26%20signs."),
        )
        assertNull(pageNote("redacted://footnote/x?t=y"))
        assertNull(pageNote("https://scpwiki.com/footnote/2"))
        assertNull("broken off in the middle of a sign", pageNote("redacted://footnote/2?t=lamp%2"))
        assertNull(pageNote("redacted://footnote/2?t=%ZZ"))
    }

    @Test
    fun `a plus sign in a note stays a plus sign, as the page's script leaves it unencoded`() = assertEquals(PageNote(1, "Made-up 1 + 1 at +5 degrees"), pageNote("redacted://footnote/1?t=Made-up%201%20+%201%20at%20+5%20degrees"))
}
