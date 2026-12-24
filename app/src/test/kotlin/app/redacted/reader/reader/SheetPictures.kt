package app.redacted.reader.reader

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.LayoutDirection
import app.redacted.reader.model.ReaderSettings
import app.redacted.reader.model.ReaderTheme
import app.redacted.reader.model.Section
import app.redacted.reader.screenshots.Screenshots
import org.junit.Test
import org.robolectric.annotation.Config

@Config(application = Application::class)
class SheetPictures : Screenshots() {
    private val sections = listOf(
        "Special Containment Procedures",
        "Description",
        "Interview Log 0000-A",
        "Addendum",
        "A name that is far longer than one line of the sheet",
    )
        .mapIndexed { index, name -> Section(name, listOf(index)) }

    @Composable
    private fun Sheet(tab: SheetTab, settings: ReaderSettings = ReaderSettings()) = Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth()) { SheetContent(tab, {}, sections, sections[1], {}, settings) {} }
    }

    @Test
    fun outline() = listOf(true, false).forEach { dark ->
        screenshot("sheet-outline-${if (dark) "dark" else "light"}", dark = dark) { Sheet(SheetTab.OUTLINE) }
    }

    @Test
    fun longFile() = listOf(1f to "sheet-outline-long", 2f to "sheet-outline-long-200").forEach { (scale, name) ->
        screenshot(name, fontScale = scale) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.fillMaxWidth()) {
                    SheetContent(SheetTab.OUTLINE, {}, sections, sections[1], {}, ReaderSettings(), SectionTimes(listOf(4, 71, 12, 120, 9), 212)) {}
                }
            }
        }
    }

    @Test
    fun light() = screenshot("sheet-light") { Sheet(SheetTab.LIGHT, ReaderSettings(ReaderTheme.SEPIA, brightness = 60, warmth = 30)) }

    @Test
    fun text() = listOf(1f to "sheet-text", 2f to "sheet-text-200").forEach { (scale, name) ->
        screenshot(name, fontScale = scale) { Sheet(SheetTab.TEXT) }
    }

    @Test
    fun spacing() = listOf(1f to "sheet-spacing", 2f to "sheet-spacing-200").forEach { (scale, name) ->
        screenshot(name, fontScale = scale) { Sheet(SheetTab.SPACING, ReaderSettings(letterSpacing = 5)) }
    }

    @Test
    fun lightLarge() = screenshot("sheet-light-200", fontScale = 2f) { Sheet(SheetTab.LIGHT) }

    @Test
    fun rightToLeft() = screenshot("sheet-outline-rtl", direction = LayoutDirection.Rtl) { Sheet(SheetTab.OUTLINE) }

    @Test
    fun place() = screenshot("place-bar") {
        Column {
            BacktrackButton {}
            PlaceBar("Special Containment Procedures", 12) {}
        }
    }
}
