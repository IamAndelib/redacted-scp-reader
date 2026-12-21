package app.redacted.reader.model

/** How the reader shows an article. A draft: fonts, spacing, warmth and tap zones join it with the reader itself. */
data class ReaderSettings(
    /** The color of the page. Null looks like the app, dark or light with the phone. */
    val theme: ReaderTheme? = null,
    val mode: ReadingMode = ReadingMode.SCROLL,
    val textSize: Int = 18,
    /** Whether pictures from other servers than the wiki's load by themselves. Those servers learn who reads. */
    val otherPictures: Boolean = false,
    /** Newspaper clippings as a card in the reading style, not on newsprint. One choice for all of them. */
    val plainClippings: Boolean = false,
) {
    companion object {
        val TEXT_SIZES = 12..30
    }
}

enum class ReaderTheme { LIGHT, SEPIA, GRAY, DARK, BLACK, TERMINAL }

enum class ReadingMode { SCROLL, PAGES }
