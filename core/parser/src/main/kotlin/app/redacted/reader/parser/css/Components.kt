package app.redacted.reader.parser.css

/**
 * What the wiki's shared components hide on a phone, for the pages that import their CSS (imported sheets aren't read
 * here). Only parts found in the corpus: the wide copy of a pair whose narrow copy is on the page too, and a control
 * with no words. Read first, as an imported sheet is, so the page's own rules still win.
 */
internal val COMPONENTS: StyleSheet = readStyles(
    // Advanced Information Methodology: the same panel in a wide and a narrow copy.
    ".desktop-aim { display: none }" +
        // The picture feature's close button, shown only while a picture is open full screen.
        ".mobile-exit { display: none }",
)
