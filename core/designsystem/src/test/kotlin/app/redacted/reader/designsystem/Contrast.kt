package app.redacted.reader.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.redacted.reader.model.Scheme
import org.junit.Assert.assertTrue

/** Contrast as WCAG defines it: 1 is none, 21 is black on white. */
internal fun contrast(a: Color, b: Color): Double {
    val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
    return (light + 0.05) / (dark + 0.05)
}

internal fun assertReadable(what: String, text: Color, behind: Color) {
    val found = contrast(text, behind)
    assertTrue("$what: contrast ${"%.2f".format(found)}, needs 4.5", found >= 4.5)
}

internal fun everyLook(check: (look: String, colors: ColorScheme) -> Unit) = Scheme.entries.forEach { scheme ->
    check("$scheme dark", scheme.colors(dark = true))
    check("$scheme light", scheme.colors(dark = false))
}
