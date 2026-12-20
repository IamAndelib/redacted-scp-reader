package app.redacted.reader.designsystem

import androidx.compose.foundation.layout.Row
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.screenshots.Screenshots
import org.junit.Test

class ScreenshotTest : Screenshots() {
    @Test
    fun badges() = listOf(true, false).forEach { dark ->
        screenshot("badges-${if (dark) "dark" else "light"}", dark = dark) {
            Row { ObjectClass.entries.take(4).forEach { ObjectClassBadge(it) } }
        }
    }
}
