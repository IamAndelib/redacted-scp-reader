package app.redacted.reader.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import app.redacted.reader.model.Scheme
import org.junit.Assert.assertTrue

internal fun assertReadable(what: String, text: Color, behind: Color) {
    val found = contrast(text, behind)
    assertTrue("$what: contrast ${"%.2f".format(found)}, needs 4.5", found >= 4.5)
}

internal fun everyLook(check: (look: String, colors: ColorScheme) -> Unit) = Scheme.entries.forEach { scheme ->
    check("$scheme dark", scheme.colors(dark = true))
    check("$scheme light", scheme.colors(dark = false))
}
