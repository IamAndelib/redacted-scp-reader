package app.redacted.reader.model

/** How the reader shows an article. A draft: fonts, spacing, warmth and tap zones join it with the reader itself. */
data class ReaderSettings(
    val theme: ReaderTheme = ReaderTheme.DARK,
    val mode: ReadingMode = ReadingMode.SCROLL,
    val textSize: Int = 18,
) {
    companion object {
        val TEXT_SIZES = 12..30
    }
}

enum class ReaderTheme { LIGHT, SEPIA, GRAY, DARK, BLACK, TERMINAL }

enum class ReadingMode { SCROLL, PAGES }
