package app.redacted.reader.archive

import android.app.Application
import app.redacted.reader.data.ArchiveView
import app.redacted.reader.reader.ProblemKind
import app.redacted.reader.screenshots.Screenshots
import org.junit.Test
import org.robolectric.annotation.Config

@Config(application = Application::class)
class ArchivePictures : Screenshots() {
    private val stacks = madeUpStacks("scp-006", "scp-005", "a-quiet-tale", "scp-2004")

    private fun archive(name: String, view: ArchiveView, dark: Boolean = true, fontScale: Float = 1f) = screenshot("archive-$name", dark = dark, fontScale = fontScale) { ArchivePage(stacks, view, ArchiveActions()) }

    private fun series(name: String, view: ArchiveView, dark: Boolean = true, fontScale: Float = 1f) = screenshot("series-$name", dark = dark, fontScale = fontScale) { SeriesPage(0, stacks, view, ArchiveActions()) }

    @Test
    fun folders() = archive("folders", ArchiveView.FOLDERS)

    @Test
    fun foldersLight() = archive("folders-light", ArchiveView.FOLDERS, dark = false)

    @Test
    fun foldersLarge() = archive("folders-200", ArchiveView.FOLDERS, fontScale = 2f)

    @Test
    fun table() = archive("table", ArchiveView.TABLE)

    @Test
    fun list() = archive("list", ArchiveView.LIST)

    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun tablet() = archive("tablet", ArchiveView.FOLDERS)

    @Test
    fun seriesFolders() = series("folders", ArchiveView.FOLDERS)

    @Test
    fun seriesTable() = series("table", ArchiveView.TABLE)

    @Test
    fun seriesTableLight() = series("table-light", ArchiveView.TABLE, dark = false)

    @Test
    fun seriesList() = series("list", ArchiveView.LIST)

    @Test
    fun seriesLarge() = series("table-200", ArchiveView.TABLE, fontScale = 2f)

    @Test
    @Config(qualifiers = SIDEWAYS)
    fun sideways() = ArchiveView.entries.forEach {
        archive("sideways-${it.name.lowercase()}", it)
        series("sideways-${it.name.lowercase()}", it)
    }

    @Test
    fun lastOpened() = lastOpened("last-opened")

    @Test
    @Config(qualifiers = SIDEWAYS)
    fun lastOpenedSideways() = lastOpened("last-opened-sideways")

    private fun lastOpened(name: String) {
        val many = madeUpStacks("a-quiet-tale", *(10..30).map { "scp-0$it" }.toTypedArray())
        screenshot(name) { LastOpenedPage(many, ArchiveView.FOLDERS, ArchiveActions()) }
        screenshot("archive-$name") { ArchivePage(many, ArchiveView.TABLE, ArchiveActions()) }
    }

    private companion object {
        const val SIDEWAYS = "w891dp-h411dp-land-xhdpi"
    }

    private fun jokes(name: String, view: ArchiveView, dark: Boolean = true, fontScale: Float = 1f) = screenshot("jokes-$name", dark = dark, fontScale = fontScale) {
        JokesPage(madeUpStacks("scp-005-j", jokes = MadeUpJokes), view, ArchiveActions())
    }

    @Test
    fun jokes() = ArchiveView.entries.forEach { jokes(it.name.lowercase(), it) }

    @Test
    fun jokesLarge() = jokes("list-200", ArchiveView.LIST, dark = false, fontScale = 2f)

    /** The end of the archive, where the jokes stand. */
    @Test
    @Config(qualifiers = "w411dp-h2600dp")
    fun jokeShelf() = ArchiveView.entries.forEach {
        screenshot("jokes-shelf-${it.name.lowercase()}") { ArchivePage(madeUpStacks(jokes = MadeUpJokes), it, ArchiveActions()) }
    }

    private fun proposals(name: String, dark: Boolean = true, fontScale: Float = 1f) = screenshot("proposals$name", dark = dark, fontScale = fontScale) { ProposalsPage(ProposalsState(madeUpProposals, null), ArchiveActions()) {} }

    @Test
    fun proposals() = proposals("")

    @Test
    fun proposalsLight() = proposals("-light", dark = false)

    @Test
    fun proposalsLarge() = proposals("-200", fontScale = 2f)

    @Test
    @Config(qualifiers = SIDEWAYS)
    fun proposalsSideways() = proposals("-sideways")

    @Test
    fun proposalsMissing() = screenshot("proposals-missing") { ProposalsPage(ProposalsState(emptyList(), ProblemKind.OFFLINE), ArchiveActions()) {} }
}
