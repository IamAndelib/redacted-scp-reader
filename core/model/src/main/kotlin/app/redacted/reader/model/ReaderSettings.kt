package app.redacted.reader.model

/** How the reader shows an article. Sizes are in the units of the screen, so they grow with the phone's own text size where text does. */
data class ReaderSettings(
    /** The color of the page. Null looks like the app, dark or light with the phone. */
    val theme: ReaderTheme? = null,
    val mode: ReadingMode = ReadingMode.SCROLL,
    val textSize: Int = 18,
    /** Whether pictures from other servers than the wiki's load by themselves. Those servers learn who reads. */
    val otherPictures: Boolean = false,
    val font: ReaderFont = ReaderFont.LITERATA,
    val alignment: ReaderAlignment = ReaderAlignment.LEFT,
    /** The height of a line, in tenths of the text size. */
    val lineSpacing: Int = 16,
    /** The room added between letters, in tenths. */
    val letterSpacing: Int = 0,
    /** The room at each side of the page. */
    val margins: Int = 24,
    val paragraphGap: Int = 16,
    /** In percent; 100 is as bright as the phone. */
    val brightness: Int = 100,
    /** In percent; 0 leaves the colors as they are. */
    val warmth: Int = 0,
) {
    /** The same settings with every value inside its range. */
    fun inRange() = copy(
        textSize = textSize.coerceIn(TEXT_SIZES),
        lineSpacing = lineSpacing.coerceIn(LINE_SPACINGS.range),
        letterSpacing = letterSpacing.coerceIn(LETTER_SPACINGS.range),
        margins = margins.coerceIn(MARGINS.range),
        paragraphGap = paragraphGap.coerceIn(PARAGRAPH_GAPS.range),
        brightness = brightness.coerceIn(BRIGHTNESS),
        warmth = warmth.coerceIn(WARMTH),
    )

    /** Page color, brightness and warmth as they were at first. */
    fun withDefaultLight() = DEFAULT.let { copy(theme = it.theme, brightness = it.brightness, warmth = it.warmth) }

    /** Font, text size and alignment as they were at first. */
    fun withDefaultText() = DEFAULT.let { copy(font = it.font, textSize = it.textSize, alignment = it.alignment) }

    /** Every kind of room between words as it was at first. */
    fun withDefaultSpacing() = DEFAULT.let {
        copy(lineSpacing = it.lineSpacing, letterSpacing = it.letterSpacing, margins = it.margins, paragraphGap = it.paragraphGap)
    }

    companion object {
        val TEXT_SIZES = 12..32
        val BRIGHTNESS = 10..100
        val WARMTH = 0..100
        val LINE_SPACINGS = Steps(12..24, 1)
        val LETTER_SPACINGS = Steps(0..30, 5)
        val MARGINS = Steps(8..48, 8)
        val PARAGRAPH_GAPS = Steps(0..32, 4)
        private val DEFAULT = ReaderSettings()
    }
}

/** What a value that is changed by minus and plus can be: anything in [range], [by] so much at a time. */
data class Steps(val range: IntRange, val by: Int) {
    fun less(value: Int) = (value - by).coerceIn(range)

    fun more(value: Int) = (value + by).coerceIn(range)
}

enum class ReaderTheme { LIGHT, SEPIA, GRAY, DARK, BLACK, TERMINAL }

enum class ReadingMode { SCROLL, PAGES }

enum class ReaderFont { LITERATA, INTER, ATKINSON, JETBRAINS_MONO, OPEN_DYSLEXIC }

enum class ReaderAlignment { LEFT, CENTER, RIGHT, JUSTIFIED }
