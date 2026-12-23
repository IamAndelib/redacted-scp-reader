package app.redacted.reader.reader

import android.app.Application
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import app.redacted.reader.archive.LocalStacks
import app.redacted.reader.archive.Stacks
import app.redacted.reader.archive.madeUpStacks
import app.redacted.reader.data.Opened
import app.redacted.reader.model.Acs
import app.redacted.reader.model.ArticleFlag
import app.redacted.reader.model.ClassLabel
import app.redacted.reader.model.DisruptionClass
import app.redacted.reader.model.ListedFile
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.RiskClass
import app.redacted.reader.screenshots.Screenshots
import org.junit.Test
import org.robolectric.annotation.Config

@Config(application = Application::class)
class OpeningPictures : Screenshots() {
    @Composable
    private fun Opening(state: ReaderState, slug: String = "scp-173", stacks: Stacks = madeUpStacks()) = AnimatedVisibility(true) {
        CompositionLocalProvider(LocalStacks provides stacks) { OpeningScreen(slug, state, transition, {}, {}, {}) }
    }

    /** Started before, changed since, and no connection now. */
    @Composable
    private fun Started() = AnimatedVisibility(true) {
        val state = ReaderState.Shown(Lamp, Resume(listOf(1), 0f, emptyList(), 4), revised = true)
        CompositionLocalProvider(LocalStacks provides madeUpStacks()) {
            OpeningScreen("scp-173", state, transition, {}, {}, {}, copyFrom = 1_797_940_800_000)
        }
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

    private val warned = ReaderState.Shown(
        Lamp.copy(contentWarnings = listOf("Gore", "Torture"), flags = setOf(ArticleFlag.ADULT)),
        revised = true,
    )

    @Test
    fun warning() = screenshot("opening-warning") { Opening(warned) }

    @Test
    fun warningLargeText() = screenshot("opening-warning-200", fontScale = 2f) { Opening(warned) }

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

    private val wordy = Stacks(
        mapOf(173 to ListedFile(173, "The Lamp That Hums Whenever Somebody Counts the Stairs Behind It, and What It Says to Those Who Stop", written = true)),
        Opened(),
    ) { null }

    @Test
    fun longTitle() = screenshot("opening-long-title-200", fontScale = 2f) { Opening(lamp, stacks = wordy) }

    @Test
    @Config(qualifiers = "w740dp-h360dp-land-xhdpi")
    fun longTitleSideways() = screenshot("opening-long-title-sideways") { Opening(lamp, stacks = wordy) }
}
