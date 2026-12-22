package app.redacted.reader.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import app.redacted.reader.model.ReaderTheme
import app.redacted.reader.model.Scheme

/** The colors of the page while reading, when the reader has picked some. Otherwise it looks like the app. */
data class ReaderColors(val page: Color, val text: Color, val quiet: Color, val link: Color, val card: Color)

val ReaderTheme.page: Color
    get() = when (this) {
        ReaderTheme.LIGHT -> Color(0xFFFAF8F3)
        ReaderTheme.SEPIA -> Color(0xFFF3E7CF)
        ReaderTheme.GRAY -> Color(0xFF3A3D42)
        ReaderTheme.DARK -> Color(0xFF121417)
        ReaderTheme.BLACK -> Color(0xFF000000)
        ReaderTheme.TERMINAL -> Color(0xFF050A06)
    }

val ReaderTheme.text: Color
    get() = when (this) {
        ReaderTheme.LIGHT -> Color(0xFF1F1D1A)
        ReaderTheme.SEPIA -> Color(0xFF3E3022)
        ReaderTheme.GRAY -> Color(0xFFF0EDE7)
        ReaderTheme.DARK -> Color(0xFFE6E2DA)
        ReaderTheme.BLACK -> Color(0xFFCFCBC3)
        ReaderTheme.TERMINAL -> Color(0xFF7CF29A)
    }

internal val ReaderTheme.isDark: Boolean get() = page.luminance() < 0.18f

/** Links keep the accent of the [scheme], as far as it can be read on this page. */
fun ReaderTheme.colors(scheme: Scheme): ReaderColors {
    val card = lerp(page, text, 0.07f)
    fun readable(color: Color) = generateSequence(0f) { it + 0.05f }.map { lerp(color, text, it.coerceAtMost(1f)) }
        .first { it == text || (contrast(it, page) >= 4.5 && contrast(it, card) >= 4.5) }
    return ReaderColors(
        page,
        text,
        quiet = readable(lerp(page, text, 0.6f)),
        link = readable(scheme.colors(isDark).primary),
        card,
    )
}

/** The color of paper as ink on [page], darker where the page is light until it can be read. */
internal fun paperOn(page: Color): Color =
    generateSequence(0f) { it + 0.05f }.map { lerp(SmallPaper, PaperInk, it.coerceAtMost(1f)) }.first {
        it == PaperInk ||
            contrast(it, page) >= 4.5
    }

/** The color of paper for words on the page around them. */
@Composable
fun paperOnPage(): Color {
    val page = MaterialTheme.colorScheme.background
    return remember(page) { paperOn(page) }
}

/** Contrast as WCAG defines it: 1 is none, 21 is black on white. */
internal fun contrast(a: Color, b: Color): Double {
    val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
    return (light + 0.05) / (dark + 0.05)
}
