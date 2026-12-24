@file:OptIn(ExperimentalTextApi::class)

package app.redacted.reader.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.redacted.reader.model.ReaderFont

// One file holds every weight. `tools/fonts.sh` makes the files.
private val Weights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

private fun font(file: Int, weight: FontWeight, style: FontStyle = FontStyle.Normal, letterSize: Float? = null) = Font(
    file,
    weight,
    style,
    variationSettings = FontVariation.Settings(
        *listOfNotNull(FontVariation.weight(weight.weight), letterSize?.let { FontVariation.Setting("opsz", it) })
            .toTypedArray(),
    ),
)

/** For the story. */
val BookFont = FontFamily(
    Weights.map { font(R.font.literata, it, letterSize = 18f) } +
        Weights.map { font(R.font.literata_italic, it, FontStyle.Italic) },
)

/** [BookFont] drawn for large sizes: finer lines and more contrast. For the number on a folder. */
val TitleFont = FontFamily(font(R.font.literata, FontWeight.SemiBold, letterSize = 72f))

private val InterFont = FontFamily(
    Weights.map { font(R.font.inter, it) } + Weights.map { font(R.font.inter_italic, it, FontStyle.Italic) },
)

private val AtkinsonFont = FontFamily(
    Weights.map { font(R.font.atkinson, it) } + Weights.map { font(R.font.atkinson_italic, it, FontStyle.Italic) },
)

private val DyslexicFont = FontFamily(
    Font(R.font.dyslexic_regular),
    Font(R.font.dyslexic_bold, FontWeight.Bold),
    Font(R.font.dyslexic_italic, style = FontStyle.Italic),
    Font(R.font.dyslexic_bold_italic, FontWeight.Bold, FontStyle.Italic),
)

/** The letters of the story, as the reader picked them. */
val ReaderFont.family: FontFamily
    get() = when (this) {
        ReaderFont.LITERATA -> BookFont
        ReaderFont.INTER -> InterFont
        ReaderFont.ATKINSON -> AtkinsonFont
        ReaderFont.JETBRAINS_MONO -> FactFont
        ReaderFont.OPEN_DYSLEXIC -> DyslexicFont
    }

/** For facts from the archive: numbers, classes, sections. */
val FactFont = FontFamily(Weights.map { font(R.font.jetbrains_mono, it) })

/** The interface: titles, buttons, labels, messages and the icons of [Glyphs]. One file for each weight. */
val PlainFont = FontFamily(
    Font(R.font.interface_regular, FontWeight.Normal),
    Font(R.font.interface_medium, FontWeight.Medium),
    Font(R.font.interface_semibold, FontWeight.SemiBold),
    Font(R.font.interface_bold, FontWeight.Bold),
)

internal val AppTypography = Typography().run {
    fun TextStyle.plain() = copy(fontFamily = PlainFont, letterSpacing = 0.sp)
    Typography(
        displayLarge.plain(), displayMedium.plain(), displaySmall.plain(),
        headlineLarge.plain(), headlineMedium.plain(), headlineSmall.plain(),
        titleLarge.plain(), titleMedium.plain(), titleSmall.plain(),
        bodyLarge.plain(), bodyMedium.plain(), bodySmall.plain(),
        labelLarge.plain(), labelMedium.plain(), labelSmall.plain(),
    )
}
