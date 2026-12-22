package app.redacted.reader.record

import android.app.Application
import app.redacted.reader.screenshots.Screenshots
import app.redacted.reader.site.SitePage
import org.junit.Test
import org.robolectric.annotation.Config

@Config(application = Application::class)
class RecordPictures : Screenshots() {
    private fun site(name: String, state: RecordState = madeUpRecord(), dark: Boolean = true, fontScale: Float = 1f) = screenshot("site-$name", dark = dark, fontScale = fontScale) { SitePage(state, {}, {}, {}, { _, _ -> }) }

    private fun log(name: String, state: RecordState = madeUpRecord(), dark: Boolean = true, fontScale: Float = 1f) = screenshot("site-log-$name", dark = dark, fontScale = fontScale) { LogPage(state, Today, { _, _ -> }, {}) }

    @Test
    fun pages() {
        site("dark")
        log("dark")
    }

    @Test
    fun light() {
        site("light", dark = false)
        log("light", dark = false)
    }

    @Test
    fun large() {
        site("200", fontScale = 2f)
        log("200", fontScale = 2f)
    }

    @Test
    fun firstDay() {
        site("empty", madeUpRecord(emptyList()))
        log("empty", madeUpRecord(emptyList()))
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xhdpi")
    fun sideways() {
        site("sideways")
        log("sideways")
    }
}
