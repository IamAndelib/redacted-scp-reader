package app.redacted.reader.reader

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import app.redacted.reader.designsystem.BookFont
import app.redacted.reader.designsystem.family
import app.redacted.reader.model.ReaderAlignment
import app.redacted.reader.model.ReaderFont
import app.redacted.reader.model.ReaderSettings

/** The settings a page is made for: as they are, every style of the app is drawn the way it is written down. */
private val Written = ReaderSettings()

/** What the reader's settings make of the page's text and the room around it. */
internal data class PageStyle(
    private val font: ReaderFont,
    private val alignment: ReaderAlignment,
    private val textSize: Int,
    private val lineSpacing: Int,
    private val letterSpacing: Int,
    val margin: Dp,
    /** The room between the blocks of the page. */
    val gap: Dp,
) {
    /** [style] as the reader wants it. What is smaller or larger than the story stays so; facts keep their own letters. */
    fun of(style: TextStyle): TextStyle {
        val read = letters(style)
        if (style.textAlign != TextAlign.Unspecified) return read
        if (alignment != ReaderAlignment.JUSTIFIED) return read.copy(textAlign = alignment.align)
        if (!style.tellsTheStory()) return read
        // The wiki is English, whatever the phone speaks: it decides where a word may break.
        return read.copy(textAlign = alignment.align, hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph, localeList = English)
    }

    /** Only its letters and lines as the reader wants them: code and the marks of a list stay where they are. */
    fun letters(style: TextStyle): TextStyle {
        val scale = textSize.toFloat() / Written.textSize
        val lines = scale * lineSpacing / Written.lineSpacing
        return style.copy(
            fontFamily = family(style.fontFamily),
            fontSize = style.fontSize.by(scale),
            lineHeight = style.lineHeight.by(lines),
            letterSpacing = spaced(style.letterSpacing),
        )
    }

    private fun family(written: FontFamily?) = if (written == BookFont ||
        (written == null && font != Written.font)
    ) {
        font.family
    } else {
        written
    }

    private fun spaced(written: TextUnit): TextUnit {
        if (letterSpacing == 0) return written
        val more = letterSpacing / 10f
        return if (written.isSpecified && written.isSp) (written.value + more).sp else more.sp
    }
}

/** Headings, facts and cells are short: stretched to both sides, they are more gap than word. */
private fun TextStyle.tellsTheStory() = fontFamily == BookFont && fontSize.value <= BookText.fontSize.value

private val English = LocaleList("en")

private fun TextUnit.by(times: Float): TextUnit = if (isSpecified) this * times else this

private val ReaderAlignment.align: TextAlign
    get() = when (this) {
        ReaderAlignment.LEFT -> TextAlign.Unspecified
        ReaderAlignment.CENTER -> TextAlign.Center
        ReaderAlignment.RIGHT -> TextAlign.Right
        ReaderAlignment.JUSTIFIED -> TextAlign.Justify
    }

internal fun ReaderSettings.pageStyle() = PageStyle(font, alignment, textSize, lineSpacing, letterSpacing, margins.dp, paragraphGap.dp)

/** The style of the page that is read here. */
internal val LocalPageStyle = compositionLocalOf { Written.pageStyle() }
