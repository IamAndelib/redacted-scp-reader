package app.redacted.reader.reader

import android.app.Application
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.Composable
import app.redacted.reader.model.Acs
import app.redacted.reader.model.ClassLabel
import app.redacted.reader.model.DisruptionClass
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.RiskClass
import app.redacted.reader.screenshots.Screenshots
import org.junit.Test
import org.robolectric.annotation.Config

@Config(application = Application::class)
class OpeningPictures : Screenshots() {
    @Composable
    private fun Opening(state: ReaderState, slug: String = "scp-173") = AnimatedVisibility(true) { OpeningScreen(slug, state, transition, {}, {}, {}) }

    /** Started before, changed since, and no connection now. */
    @Composable
    private fun Started() = AnimatedVisibility(true) {
        val state = ReaderState.Shown(Lamp, Resume(listOf(1), 0f, emptyList(), 4), revised = true)
        OpeningScreen("scp-173", state, transition, {}, {}, {}, copyFrom = 1_797_940_800_000)
    }

    @Test
    fun started() {
        screenshot("opening-started") { Started() }
        screenshot("opening-started-200", fontScale = 2f) { Started() }
    }

    @Test
    @Config(qualifiers = "w740dp-h360dp-land-xhdpi")
    fun startedSideways() = screenshot("opening-started-sideways") { Started() }

    private val lamp = ReaderState.Shown(Lamp)

    @Test
    fun loading() = screenshot("opening-loading") { Opening(ReaderState.Loading) }

    @Test
    fun summary() = screenshot("opening-summary") { Opening(lamp) }

    @Test
    fun light() = screenshot("opening-light", dark = false) {
        Opening(ReaderState.Shown(Lamp.copy(classes = listOf(ClassLabel(ObjectClass.ESOTERIC, "Ticonderoga")))))
    }

    @Test
    fun largeText() = screenshot("opening-200", fontScale = 2f) { Opening(lamp) }

    @Test
    @Config(qualifiers = "w740dp-h360dp-land-xhdpi")
    fun sideways() = screenshot("opening-sideways") { Opening(lamp) }

    @Test
    @Config(qualifiers = "w740dp-h360dp-land-xhdpi")
    fun sidewaysLargeText() = screenshot("opening-sideways-200", fontScale = 2f) { Opening(lamp) }

    @Test
    fun problem() = screenshot("opening-problem", fontScale = 1.3f) {
        Opening(ReaderState.Problem(ProblemKind.OFFLINE), "sixty-characters-are-as-long-as-the-name-of-a-file-ever-gets")
    }

    @Test
    fun classBar() = listOf(true, false).forEach { dark ->
        screenshot("opening-class-bar-${if (dark) "dark" else "light"}", dark = dark) {
            Opening(ReaderState.Shown(Lamp.copy(acs = Acs(ObjectClass.EUCLID, 2, null, DisruptionClass.VLAM, RiskClass.CAUTION))))
        }
    }
}
