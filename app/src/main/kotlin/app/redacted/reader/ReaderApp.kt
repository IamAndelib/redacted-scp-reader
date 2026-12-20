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
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.redacted.reader.home.HomeScreen
import app.redacted.reader.library.LibraryScreen
import app.redacted.reader.offline.OfflineScreen
import app.redacted.reader.orientation.OrientationScreen
import kotlinx.serialization.Serializable

@Serializable data object Home
@Serializable data object Library
@Serializable data object Orientation
@Serializable data object Offline

private enum class TopTab(val route: Any, @param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    HOME(Home, R.string.tab_home, R.drawable.ic_home),
    LIBRARY(Library, R.string.tab_library, R.drawable.ic_library),
    ORIENTATION(Orientation, R.string.tab_orientation, R.drawable.ic_orientation),
    OFFLINE(Offline, R.string.tab_offline, R.drawable.ic_offline),
}

/** The tabs and the screens behind them: a bar at the bottom on phones, a rail at the side on wide screens. */
@Composable
fun ReaderApp() {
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
