package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderSettingsTest {
    private val changed = ReaderSettings(
        ReaderTheme.SEPIA, ReadingMode.PAGES, 24, true, ReaderFont.INTER, ReaderAlignment.RIGHT, 20, 10, 8, 32, 40, 70,
    )

    @Test
    fun `a reset takes back what its tab holds and nothing else`() {
        val start = ReaderSettings()
        assertEquals(changed.copy(theme = start.theme, brightness = start.brightness, warmth = start.warmth), changed.withDefaultLight())
        assertEquals(changed.copy(font = start.font, textSize = start.textSize, alignment = start.alignment), changed.withDefaultText())
        val spacing = changed.copy(
            lineSpacing = start.lineSpacing,
            letterSpacing = start.letterSpacing,
            margins = start.margins,
            paragraphGap = start.paragraphGap,
        )
        assertEquals(spacing, changed.withDefaultSpacing())
    }

    @Test
    fun `minus and plus stop at the ends`() {
        val margins = ReaderSettings.MARGINS
        assertEquals(listOf(16, 32), listOf(margins.less(24), margins.more(24)))
        assertEquals(listOf(8, 48), listOf(margins.less(8), margins.more(48)))
    }

    @Test
    fun `the defaults are inside their ranges`() = assertEquals(ReaderSettings(), ReaderSettings().inRange())
}
