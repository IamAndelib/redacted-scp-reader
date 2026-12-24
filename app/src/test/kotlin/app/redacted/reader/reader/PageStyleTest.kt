package app.redacted.reader.reader

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import app.redacted.reader.designsystem.BookFont
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.family
import app.redacted.reader.model.ReaderAlignment
import app.redacted.reader.model.ReaderFont
import app.redacted.reader.model.ReaderSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class PageStyleTest {
    private val small = TextStyle(fontFamily = FactFont, fontSize = 14.sp, lineHeight = 21.sp, letterSpacing = 1.2.sp)

    @Test
    fun `at the defaults every style is as it is written`() {
        val page = ReaderSettings().pageStyle()
        listOf(BookText, small).forEach { assertEquals(it, page.of(it)) }
    }

    @Test
    fun `small text grows with the story and stays smaller`() {
        val style = ReaderSettings(textSize = 27, lineSpacing = 24).pageStyle().of(small)
        assertEquals(21f, style.fontSize.value, 0.01f)
        assertEquals(21f * 1.5f * 1.5f, style.lineHeight.value, 0.01f)
    }

    @Test
    fun `another font is for the story, not for the facts`() {
        val page = ReaderSettings(font = ReaderFont.OPEN_DYSLEXIC).pageStyle()
        assertEquals(ReaderFont.OPEN_DYSLEXIC.family, page.of(BookText).fontFamily)
        assertEquals("a table's cell", ReaderFont.OPEN_DYSLEXIC.family, page.of(TextStyle(fontSize = 14.sp)).fontFamily)
        assertEquals(FactFont, page.of(small).fontFamily)
        assertEquals(BookFont, ReaderSettings().pageStyle().of(BookText).fontFamily)
    }

    @Test
    fun `room between letters comes on top of what a style has`() {
        val page = ReaderSettings(letterSpacing = 5).pageStyle()
        assertEquals(1.7f, page.of(small).letterSpacing.value, 0.01f)
        assertEquals(0.5f, page.of(BookText).letterSpacing.value, 0.01f)
    }

    @Test
    fun `the reader's side is for what has none of its own`() {
        val page = ReaderSettings(alignment = ReaderAlignment.JUSTIFIED).pageStyle()
        assertEquals(TextAlign.Justify to Hyphens.Auto, page.of(BookText).run { textAlign to hyphens })
        assertEquals(TextAlign.End, page.of(small.copy(textAlign = TextAlign.End)).textAlign)
    }

    @Test
    fun `only the story is stretched to both sides`() {
        val page = ReaderSettings(alignment = ReaderAlignment.JUSTIFIED).pageStyle()
        val title = BookText.copy(fontSize = 32.sp)
        listOf("a fact" to small, "a title" to title, "a table's cell" to TextStyle(fontSize = 14.sp)).forEach { (what, style) ->
            assertEquals(what, TextAlign.Unspecified to Hyphens.Unspecified, page.of(style).run { textAlign to hyphens })
        }
        val centered = ReaderSettings(alignment = ReaderAlignment.CENTER).pageStyle()
        listOf(small, title, BookText).forEach { assertEquals(TextAlign.Center, centered.of(it).textAlign) }
    }

    @Test
    fun `code grows too, but no side and no hyphens are put to it`() {
        val style = ReaderSettings(textSize = 27, alignment = ReaderAlignment.JUSTIFIED).pageStyle().letters(small)
        assertEquals(21f, style.fontSize.value, 0.01f)
        assertEquals(TextAlign.Unspecified to Hyphens.Unspecified, style.run { textAlign to hyphens })
    }
}
