package app.redacted.reader

import org.junit.Assert.assertTrue
import org.junit.Test

class PageMotionTest {
    /** Building the page below takes the first moments, and many phones run animations at half their length. */
    @Test
    fun `most of the way is still to come when the first pictures are late`() {
        val late = 80f
        val done = PageMotion.Settle.transform(late / (PageMotion.MILLIS / 2))
        assertTrue("${(done * 100).toInt()}% of the way is over after $late ms", done < 0.5f)
    }
}
