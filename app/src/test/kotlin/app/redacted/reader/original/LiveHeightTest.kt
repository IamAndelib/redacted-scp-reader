package app.redacted.reader.original

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveHeightTest {
    private val height = LiveHeight(start = 200, least = 120, most = 600)

    @Test
    fun `the frame is as high as its page needs, within its limits`() {
        listOf(350 to 350, 90 to 120, 5_000 to 600, 0 to 600).forEach { (needed, high) ->
            height.ask(needed)
            assertEquals(high, height.now)
        }
    }

    @Test
    fun `a page that is always a little higher than its frame doesn't grow without end`() {
        repeat(40) { height.ask(height.now + 16) }
        assertTrue("${height.now}", height.now < 300)
    }
}
