package app.redacted.reader.designsystem

import androidx.compose.ui.graphics.Color
import app.redacted.reader.model.ReaderTheme
import app.redacted.reader.model.Scheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderColorsTest {
    private fun everyPage(check: (look: String, colors: ReaderColors) -> Unit) = Scheme.entries.forEach { scheme ->
        ReaderTheme.entries.forEach { check("$it in $scheme", it.colors(scheme)) }
    }

    @Test
    fun `text on every page color reaches 7 to 1`() = everyPage { look, colors ->
        val found = contrast(colors.text, colors.page)
        assertTrue("$look: $found", found >= 7)
    }

    @Test
    fun `links, quiet text and section names reach 4_5 to 1 on every page color`() = everyPage { look, colors ->
        assertReadable("$look link", colors.link, colors.page)
        assertReadable("$look quiet text", colors.quiet, colors.page)
        assertReadable("$look link on a card", colors.link, colors.card)
        assertReadable("$look quiet text on a card", colors.quiet, colors.card)
    }

    @Test
    fun `a link keeps the color of the scheme where that is readable`() {
        val accent = Scheme.NIGHT_SHIFT.colors(dark = true).primary
        assertEquals(accent, ReaderTheme.DARK.colors(Scheme.NIGHT_SHIFT).link)
        assertEquals(Color(0xFF7CF29A), ReaderTheme.TERMINAL.colors(Scheme.NIGHT_SHIFT).text)
    }

    @Test
    fun `paper can be read on every page`() {
        everyLook { look, colors -> assertReadable("paper, $look", paperOn(colors.background), colors.background) }
        ReaderTheme.entries.forEach { assertReadable("paper, $it", paperOn(it.page), it.page) }
        assertEquals(SmallPaper, paperOn(ReaderTheme.BLACK.page))
    }
}
