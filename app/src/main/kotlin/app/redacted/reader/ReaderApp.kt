package app.redacted.reader

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.redacted.reader.home.HomeScreen
import app.redacted.reader.library.LibraryScreen
import app.redacted.reader.offline.OfflineScreen
import app.redacted.reader.orientation.OrientationScreen
import app.redacted.reader.reader.ReaderScreen
import kotlinx.serialization.Serializable

/** Everything with the tab bar. */
@Serializable data object Tabs
@Serializable data object Home
@Serializable data object Library
@Serializable data object Orientation
@Serializable data object Offline

/** One article, over the whole screen. */
@Serializable data class ReadFile(val slug: String)

private enum class TopTab(val route: Any, @param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    HOME(Home, R.string.tab_home, R.drawable.ic_home),
    LIBRARY(Library, R.string.tab_library, R.drawable.ic_library),
    ORIENTATION(Orientation, R.string.tab_orientation, R.drawable.ic_orientation),
    OFFLINE(Offline, R.string.tab_offline, R.drawable.ic_offline),
}

@Composable
fun ReaderApp() {
    val navController = rememberNavController()
    NavHost(navController, startDestination = Tabs) {
        composable<Tabs> { TabScreens() }
        composable<ReadFile> { entry ->
            ReaderScreen(
                slug = entry.toRoute<ReadFile>().slug,
                onBack = { if (entry.isOnScreen()) navController.popBackStack() },
                onOpen = { if (entry.isOnScreen()) navController.navigate(ReadFile(it)) },
            )
        }
    }
}

/** False while this screen is leaving, so a second quick tap does nothing. */
private fun NavBackStackEntry.isOnScreen() = lifecycle.currentState == Lifecycle.State.RESUMED

/** The tabs and the screens behind them: a bar at the bottom on phones, a rail at the side on wide screens. */
@Composable
private fun TabScreens() {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TopTab.entries.forEach { tab ->
                item(
                    selected = entry?.destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true,
                    onClick = {
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                    label = { TabLabel(stringResource(tab.label)) },
                )
            }
        },
    ) {
        NavHost(navController, startDestination = Home) {
            composable<Home> { HomeScreen() }
            composable<Library> { LibraryScreen() }
            composable<Orientation> { OrientationScreen() }
            composable<Offline> { OfflineScreen() }
        }
    }
}

/** Shrinks a label that is too wide for its tab, so large text sizes don't break a word in two. */
@Composable
private fun TabLabel(text: String) {
    val largest = LocalTextStyle.current.fontSize
    Text(text, maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = largest))
}
