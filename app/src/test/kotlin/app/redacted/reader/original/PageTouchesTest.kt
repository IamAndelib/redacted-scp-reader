package app.redacted.reader.original

import org.junit.Assert.assertTrue
import org.junit.Test

class PageTouchesTest {
    @Test
    fun `the page is fitted at once, before the rest of it has come in`() {
        assertTrue(PAGE_TOUCHES, PAGE_TOUCHES.startsWith(FIT_PAGE))
    }

    @Test
    fun `pictures and footnote numbers are touched once the page's text is all there`() {
        val waits = PAGE_TOUCHES.substringAfter(FIT_PAGE)
        assertTrue(waits, waits.contains("DOMContentLoaded"))
        assertTrue(waits, waits.contains(SAFE_PICTURES) && waits.contains(NOTE_LINKS))
    }

    @Test
    fun `a picture linked by http is asked for over https`() {
        assertTrue(SAFE_PICTURES, SAFE_PICTURES.contains("img[src^=\"http:\"]"))
        assertTrue(SAFE_PICTURES, SAFE_PICTURES.contains("'https:'"))
    }
}
