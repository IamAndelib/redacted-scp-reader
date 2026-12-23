package app.redacted.reader

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.redacted.reader.archive.ArchiveScreen
import app.redacted.reader.archive.JokesScreen
import app.redacted.reader.archive.LastOpenedScreen
import app.redacted.reader.archive.OpenFile
import app.redacted.reader.archive.ProposalsScreen
import app.redacted.reader.archive.SeriesScreen
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.model.PROPOSALS
import app.redacted.reader.orientation.OrientationScreen
import app.redacted.reader.record.LogScreen
import app.redacted.reader.site.SiteScreen

/** The app's tabs, in their order. */
internal enum class TopTab(val route: Any, @param:StringRes val label: Int, val icon: String) {
    SITE(Site, R.string.tab_site, Glyphs.SITE),
    ARCHIVE(Archive, R.string.tab_archive, Glyphs.ARCHIVE),
    ORIENTATION(Orientation, R.string.tab_orientation, Glyphs.ORIENTATION),
    EVIDENCE(Evidence, R.string.tab_evidence, Glyphs.EVIDENCE),
}

/** The tabs and the screens behind them: a bar at the bottom on phones, a rail at the side on wide and on low screens. */
@Composable
internal fun TabScreens(onTab: (name: Int) -> Unit, onQuery: () -> Unit, onResume: (slug: String) -> Unit, onOpen: OpenFile) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val tab = TopTab.entries.find { entry?.destination?.isIn(it) == true }
    LaunchedEffect(tab) { tab?.let { onTab(it.label) } }

    val usual = NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(currentWindowAdaptiveInfoV2())
    val low = liesLow()
    val room = Modifier.padding(
        vertical = if (low) railRoom(LocalConfiguration.current.screenHeightDp, LocalDensity.current.fontScale) else 0.dp,
    )
    NavigationSuiteScaffold(
        // The library keeps the bar on a phone lying sideways, where it takes a third of the height.
        layoutType = if (low) NavigationSuiteType.NavigationRail else usual,
        navigationSuiteItems = {
            TopTab.entries.forEach { tab ->
                val selected = entry?.destination?.isIn(tab) == true
                item(
                    selected = selected,
                    onClick = { navController.choose(tab) },
                    icon = { Glyph(tab.icon, null) },
                    modifier = room,
                    label = { TabLabel(stringResource(tab.label)) },
                )
            }
        },
    ) {
        TabPages(navController, Modifier.clearBelow(), onQuery, onResume, onOpen)
    }
}

/**
 * The room above and below each tab of the rail, so that they spread over a [height] in dp: by itself the rail crowds them
 * at the top. A tab is an icon and one line of text that grows with [fontScale]; what they need comes first.
 */
internal fun railRoom(height: Int, fontScale: Float): Dp {
    val tabs = TopTab.entries.size
    val tab = 44 + 16 * fontScale
    // The rail's own room: 4 dp at both ends and between the tabs.
    return ((height - tabs * tab - (tabs + 1) * 4) / (2 * tabs)).coerceIn(0f, 16f).dp
}

// What opens within the archive slides over the page it came from: that one stays below, and with it the touch.
private val Covered: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    (if (targetState.destination.isInArchive()) PageMotion.cover else PageMotion.hideTab)(this)
}

private val Uncovered: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    (if (initialState.destination.isInArchive()) PageMotion.uncover else PageMotion.showTab)(this)
}

/** A page that opens within the archive, over the one it came from. */
private inline fun <reified T : Any> NavGraphBuilder.archivePage(noinline content: @Composable (entry: NavBackStackEntry) -> Unit) =
    composable<T>(
        enterTransition = PageMotion.open,
        exitTransition = Covered,
        popEnterTransition = Uncovered,
        popExitTransition = PageMotion.close,
    ) { content(it) }

/** What each tab shows, and what opens within the archive. */
@Composable
private fun TabPages(
    navController: NavHostController,
    modifier: Modifier,
    onQuery: () -> Unit,
    onResume: (slug: String) -> Unit,
    onOpen: OpenFile,
) {
    // The list of 001 is a page of the archive, so the tabs stay.
    fun opens(entry: NavBackStackEntry): OpenFile = { slug, from ->
        if (slug == PROPOSALS) navController.go(entry, NumberOne) else onOpen(slug, from)
    }
    NavHost(
        navController,
        startDestination = Site,
        modifier = modifier,
        enterTransition = PageMotion.showTab,
        exitTransition = PageMotion.hideTab,
        predictivePopEnterTransition = { edge ->
            if (initialState.destination.isInArchive()) PageMotion.uncoverByHand(this, edge) else PageMotion.showTab(this)
        },
        predictivePopExitTransition = { edge ->
            if (initialState.destination.isInArchive()) PageMotion.closeByHand(this, edge) else PageMotion.hideTab(this)
        },
    ) {
        composable<Site>(exitTransition = Covered, popEnterTransition = Uncovered) { entry ->
            SiteScreen({ navController.go(entry, LastOpened) }, onQuery, onResume, opens(entry))
        }
        composable<Archive>(exitTransition = Covered, popEnterTransition = Uncovered) { entry ->
            ArchiveScreen(
                { navController.go(entry, SeriesFiles(it)) },
                { navController.go(entry, LastOpened) },
                { navController.go(entry, JokeFiles) },
                onQuery,
                opens(entry),
            )
        }
        archivePage<SeriesFiles> { entry ->
            SeriesScreen(entry.toRoute<SeriesFiles>().series, { navController.back(entry) }, onQuery, opens(entry))
        }
        archivePage<NumberOne> { entry -> ProposalsScreen({ navController.back(entry) }, onQuery, onOpen) }
        archivePage<JokeFiles> { entry -> JokesScreen({ navController.back(entry) }, onQuery, onOpen) }
        archivePage<LastOpened> { entry ->
            LastOpenedScreen({ navController.back(entry) }, onQuery, opens(entry))
        }
        composable<Orientation> { OrientationScreen() }
        composable<Evidence> { LogScreen(onOpen) }
    }
}

private fun NavDestination.isIn(tab: TopTab) = hierarchy.any { it.hasRoute(tab.route::class) } || (tab == TopTab.ARCHIVE && isInArchive())

/** A page of its own within the archive. */
private fun NavDestination.isInArchive() =
    hasRoute<SeriesFiles>() || hasRoute<LastOpened>() || hasRoute<NumberOne>() || hasRoute<JokeFiles>()

/** What a tap on [tab] does. The tab the reader is in already goes back to its own first screen. */
internal fun NavController.choose(tab: TopTab) {
    // The Site page is always the lowest one. What lies on it belongs to other tabs, which find it again.
    if (tab == TopTab.SITE) {
        popBackStack(tab.route, inclusive = false, saveState = true)
        return
    }
    val isHere = currentDestination?.isIn(tab) == true
    // From the Site page the last opened files are open without the archive below them.
    if (!isHere || !popBackStack(tab.route, inclusive = false)) show(tab)
}

/** Each tab keeps what was open in it. */
private fun NavController.show(tab: TopTab) = navigate(tab.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** Shrinks a label that is too wide for its tab, so large text sizes don't break a word in two. */
@Composable
private fun TabLabel(text: String) {
    val largest = LocalTextStyle.current.fontSize
    // The rail gives its labels no margin.
    val margin = if (liesLow()) 5.dp else 0.dp
    Text(
        text,
        Modifier.padding(horizontal = margin),
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = largest),
    )
}

/**
 * Tells the insets inside that the window's bottom below this (the tab bar) is kept clear already, so a screen that pads
 * for the keyboard pads only by what the keyboard covers of it.
 */
@Composable
private fun Modifier.clearBelow(): Modifier {
    var below by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    return onGloballyPositioned { place ->
        val window = place.findRootCoordinates().size.height
        below = with(density) { (window - place.boundsInRoot().bottom).coerceAtLeast(0f).toDp() }
    }.consumeWindowInsets(PaddingValues(bottom = below))
}
