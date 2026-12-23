package app.redacted.reader

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import org.junit.Assert.assertEquals
import org.junit.Test

/** Where the tabs lead, with a word in place of each page. */
class TabsTest : ScreenTest() {
    private lateinit var tabs: NavHostController

    private fun start() = screen.setContent {
        tabs = rememberNavController()
        NavHost(tabs, startDestination = Site) {
            composable<Site> { Text("site") }
            composable<Archive> { Text("archive") }
            composable<SeriesFiles> { Text("series") }
            composable<LastOpened> { Text("last opened") }
            composable<JokeFiles> { Text("jokes") }
            composable<Orientation> { Text("orientation") }
            composable<Evidence> { Text("log") }
        }
    }

    private fun tap(tab: TopTab, leadsTo: String) {
        screen.runOnUiThread { tabs.choose(tab) }
        screen.onNodeWithText(leadsTo).assertIsDisplayed()
    }

    private fun open(page: Any, shows: String) {
        screen.runOnUiThread { tabs.navigate(page) }
        screen.onNodeWithText(shows).assertIsDisplayed()
    }

    @Test
    fun `from the last opened files, opened on the Site page, every tab leads to its own page`() {
        start()
        open(LastOpened, "last opened")
        tap(TopTab.ARCHIVE, "archive")
        tap(TopTab.SITE, "site")
        open(LastOpened, "last opened")
        tap(TopTab.EVIDENCE, "log")
        tap(TopTab.SITE, "site")
        open(LastOpened, "last opened")
        tap(TopTab.SITE, "site")
    }

    @Test
    fun `the archive keeps what was open in it`() {
        start()
        tap(TopTab.ARCHIVE, "archive")
        open(SeriesFiles(2), "series")
        tap(TopTab.EVIDENCE, "log")
        tap(TopTab.ARCHIVE, "series")
        tap(TopTab.SITE, "site")
        tap(TopTab.ARCHIVE, "series")
        tap(TopTab.ARCHIVE, "archive")
    }

    @Test
    fun `the tabs at the side share the height of a phone held sideways, and never need more than there is`() {
        assertEquals(12.9f, railRoom(363, 1f).value, 0.1f)
        assertEquals(0f, railRoom(320, 2f).value, 0f)
    }
}
