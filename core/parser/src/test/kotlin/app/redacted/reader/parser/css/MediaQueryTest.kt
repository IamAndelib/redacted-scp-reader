package app.redacted.reader.parser.css

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout

/** A phone, 400 by 800 CSS pixels, upright, touch only, light: which queries match it. */
class MediaQueryTest {
    /** A reader that stops moving through the text fails here instead of stalling the build. */
    @get:Rule
    val limit: Timeout = Timeout.seconds(10)

    private fun yes(query: String) = assertTrue(query, matchesPhone(query))

    private fun no(query: String) = assertFalse(query, matchesPhone(query))

    @Test
    fun `widths and heights, in px, em and rem`() {
        yes("(max-width: 600px)")
        yes("(max-width: 400px)")
        no("(min-width: 401px)")
        yes("(max-width: 47.9375rem)")
        no("(min-width: 50em)")
        yes("(min-height: 700px)")
        yes("(max-device-width: 480px)")
        no("(max-width: 20vw)")
    }

    @Test
    fun `ranges written with signs`() {
        yes("(width <= 600px)")
        yes("(400px <= width)")
        no("(width > 400px)")
        yes("(300px < width < 500px)")
        no("(500px < width < 900px)")
    }

    @Test
    fun `media types, and, or, not, only`() {
        yes("")
        yes("all")
        yes("screen")
        yes("only screen and (max-width: 768px)")
        no("print")
        no("not screen")
        yes("not print")
        yes("screen and (max-width: 600px) and (orientation: portrait)")
        no("screen and (orientation: landscape)")
        yes("print, (max-width: 600px)")
        yes("(min-width: 900px) or (max-width: 600px)")
        yes("not (min-width: 900px)")
        no("not all and (max-width: 600px)")
    }

    @Test
    fun `a phone is touch only, light, and sharp`() {
        yes("(hover: none)")
        no("(hover: hover)")
        no("(hover)")
        yes("(pointer: coarse)")
        no("(any-pointer: fine)")
        yes("(prefers-color-scheme: light)")
        no("(prefers-color-scheme: dark)")
        yes("(min-resolution: 2dppx)")
        yes("(-webkit-min-device-pixel-ratio: 2)")
        yes("(max-aspect-ratio: 1/1)")
        yes("(orientation)")
    }

    @Test
    fun `what is unknown doesn't match, even when negated`() {
        no("(min-width: 600px) and (frobnicate: 2)")
        no("not (frobnicate: 2)")
        no("handheld")
        no("(max-width: 600px")
        no("screen and")
    }
}
