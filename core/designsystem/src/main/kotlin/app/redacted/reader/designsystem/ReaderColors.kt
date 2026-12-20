package app.redacted.reader.designsystem

import androidx.compose.ui.graphics.Color
import app.redacted.reader.model.ReaderTheme

/** Page and text color while reading. */
data class ReaderColors(val page: Color, val text: Color)

val ReaderTheme.colors: ReaderColors
    get() = when (this) {
        ReaderTheme.LIGHT -> ReaderColors(Color(0xFFFAF8F3), Color(0xFF1F1D1A))
        ReaderTheme.SEPIA -> ReaderColors(Color(0xFFF3E7CF), Color(0xFF4A3B28))
        ReaderTheme.GRAY -> ReaderColors(Color(0xFF3A3D42), Color(0xFFE6E3DD))
        ReaderTheme.DARK -> ReaderColors(Color(0xFF121417), Color(0xFFE6E2DA))
        ReaderTheme.BLACK -> ReaderColors(Color(0xFF000000), Color(0xFFCFCBC3))
        ReaderTheme.TERMINAL -> ReaderColors(Color(0xFF050A06), Color(0xFF7CF29A))
    }
