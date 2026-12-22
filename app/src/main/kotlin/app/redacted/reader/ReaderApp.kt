package app.redacted.reader

import androidx.annotation.StringRes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.redacted.reader.archive.ArchiveScreen
import app.redacted.reader.archive.OpenFile
import app.redacted.reader.archive.SeriesScreen
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.evidence.EvidenceScreen
import app.redacted.reader.orientation.OrientationScreen
import app.redacted.reader.original.OriginalScreen
import app.redacted.reader.query.QueryScreen
import app.redacted.reader.reader.LocalBarIcons
import app.redacted.reader.reader.ReaderScreen
import app.redacted.reader.reader.Stage
import app.redacted.reader.room.FootageScreen
import app.redacted.reader.room.GrowingStills
import app.redacted.reader.room.StillRoute
import app.redacted.reader.site.SiteScreen
import kotlinx.serialization.Serializable

/** Everything with the tab bar. */
@Serializable data object Tabs

@Serializable data object Site

@Serializable data object Archive

/** One series of the archive, counted from 0. */
@Serializable data class SeriesFiles(val series: Int)

/** Looking for a file, over the whole screen. */
@Serializable data object Query

@Serializable data object Orientation

@Serializable data object Evidence

/**
 * One file, over the whole screen. With [summary], it opens at its folder, which comes out of [from]: the left, top, right
 * and bottom of what was tapped, if that is known.
 */
@Serializable data class ReadFile(val slug: String, val summary: Boolean = false, val from: List<Float> = emptyList())

/** A file opened at its folder, from the place [from] on the screen. */
private fun folderOf(slug: String, from: Rect?) = ReadFile(slug, summary = true, from?.run { listOf(left, top, right, bottom) }.orEmpty())

private fun ReadFile.place(): Rect? = from.takeIf { it.size == 4 }?.let { (left, top, right, bottom) -> Rect(left, top, right, bottom) }

/** A video in the viewing room; [original] and [title] open the wiki's page when it can't play in apps. */
@Serializable data class Footage(val site: String, val id: String, val name: String, val original: String, val title: String)

/**
 * A page of the web, inside the app: a file's original, opened at [hint] among its withheld parts [hints], or wherever a
 * link leads.
 */
@Serializable data class WebPage(val url: String, val title: String, val hint: String? = null, val hints: List<String> = emptyList())

private const val STAGE = "stage"

/** Whether this is a file whose folder is still on screen. The folder moves by itself, so the screens stay in place. */
internal fun NavBackStackEntry.showsFolder(): Boolean =
    destination.hasRoute<ReadFile>() && savedStateHandle[STAGE] ?: startStage() == Stage.SUMMARY

private fun NavBackStackEntry.startStage() = if (toRoute<ReadFile>().summary) Stage.SUMMARY else Stage.READING

private enum class TopTab(val route: Any, @param:StringRes val label: Int, val icon: String) {
    SITE(Site, R.string.tab_site, Glyphs.SITE),
    ARCHIVE(Archive, R.string.tab_archive, Glyphs.ARCHIVE),
    ORIENTATION(Orientation, R.string.tab_orientation, Glyphs.ORIENTATION),
    EVIDENCE(Evidence, R.string.tab_evidence, Glyphs.EVIDENCE),
}

@Composable
fun ReaderApp() {
    LocalBarIcons.current.Apply()
    val navController = rememberNavController()
    var home by rememberSaveable { mutableIntStateOf(R.string.tab_site) }
    GrowingStills {
        NavHost(
            navController,
            startDestination = Tabs,
            enterTransition = PageMotion.open,
            exitTransition = PageMotion.cover,
            popEnterTransition = PageMotion.uncover,
            popExitTransition = PageMotion.close,
            predictivePopEnterTransition = PageMotion.uncoverByHand,
            predictivePopExitTransition = PageMotion.closeByHand,
        ) {
            composable<Tabs> { entry ->
                TabScreens(
                    onTab = { home = it },
                    onQuery = { if (entry.isOnScreen()) navController.navigate(Query) },
                    onOpen = { slug, from -> if (entry.isOnScreen()) navController.navigate(folderOf(slug, from)) },
                )
            }
            composable<Query> { entry ->
                QueryScreen(
                    onOpen = { slug, from -> if (entry.isOnScreen()) navController.navigate(folderOf(slug, from)) },
                    onBack = { if (entry.isOnScreen()) navController.popBackStack() },
                )
            }
            composable<ReadFile> { entry ->
                val stage by entry.savedStateHandle.getStateFlow(STAGE, entry.startStage()).collectAsStateWithLifecycle()
                StillRoute(this) {
                    CompositionLocalProvider(LocalHome provides home) {
                        ReaderScreen(
                            slug = entry.toRoute<ReadFile>().slug,
                            stage,
                            shown = transition,
                            from = entry.toRoute<ReadFile>().place(),
                            onRead = { entry.savedStateHandle[STAGE] = Stage.READING },
                            onBack = { if (entry.isOnScreen()) navController.popBackStack() },
                            onOpen = { if (entry.isOnScreen()) navController.navigate(ReadFile(it)) },
                            onSite = { if (entry.isOnScreen()) navController.popBackStack(Tabs, inclusive = false) },
                            onWeb = { url, title, hint, hints ->
                                if (entry.isOnScreen()) navController.navigate(WebPage(url, title, hint, hints))
                            },
                            onFootage = { site, id, name, original, title ->
                                if (entry.isOnScreen()) navController.navigate(Footage(site, id, name, original, title))
                            },
                        )
                    }
                }
            }
            // The room fades in and out around the still, which grows from the card and back.
            composable<Footage>(
                enterTransition = { fadeIn() },
                exitTransition = { fadeOut() },
                popEnterTransition = { fadeIn() },
                popExitTransition = { fadeOut() },
            ) { entry ->
                val footage = entry.toRoute<Footage>()
                StillRoute(this) {
                    FootageScreen(
                        footage.site,
                        footage.id,
                        footage.name,
                        onOriginal = { if (entry.isOnScreen()) navController.navigate(WebPage(footage.original, footage.title)) },
                        onClose = { if (entry.isOnScreen()) navController.popBackStack() },
                    )
                }
            }
            composable<WebPage> { entry ->
                val page = entry.toRoute<WebPage>()
                OriginalScreen(
                    page.url,
                    page.title,
                    page.hint,
                    page.hints,
                    onFile = { if (entry.isOnScreen()) navController.navigate(ReadFile(it)) },
                    onClose = { if (entry.isOnScreen()) navController.popBackStack() },
                )
            }
        }
    }
}

/** False while this screen is leaving, so a second quick tap does nothing. */
private fun NavBackStackEntry.isOnScreen() = lifecycle.currentState == Lifecycle.State.RESUMED

/** The tabs and the screens behind them: a bar at the bottom on phones, a rail at the side on wide screens. */
@Composable
internal fun TabScreens(onTab: (name: Int) -> Unit, onQuery: () -> Unit, onOpen: OpenFile) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val tab = TopTab.entries.find { entry?.destination?.isIn(it) == true }
    LaunchedEffect(tab) { tab?.let { onTab(it.label) } }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TopTab.entries.forEach { tab ->
                val selected = entry?.destination?.isIn(tab) == true
                item(
                    selected = selected,
                    // The tab the reader is in already goes back to its own first screen.
                    onClick = { if (selected) navController.popBackStack(tab.route, inclusive = false) else navController.show(tab) },
                    icon = { Glyph(tab.icon, null) },
                    label = { TabLabel(stringResource(tab.label)) },
                )
            }
        },
    ) {
        NavHost(
            navController,
            startDestination = Site,
            modifier = Modifier.clearBelow(),
            enterTransition = PageMotion.showTab,
            exitTransition = PageMotion.hideTab,
            predictivePopEnterTransition = { PageMotion.showTab(this) },
            predictivePopExitTransition = { edge ->
                if (initialState.destination.hasRoute<SeriesFiles>()) PageMotion.closeByHand(this, edge) else PageMotion.hideTab(this)
            },
        ) {
            composable<Site> { SiteScreen(onQuery) }
            composable<Archive> { entry ->
                ArchiveScreen({ if (entry.isOnScreen()) navController.navigate(SeriesFiles(it)) }, onQuery, onOpen)
            }
            composable<SeriesFiles>(
                enterTransition = PageMotion.open,
                popExitTransition = PageMotion.close,
            ) { entry ->
                SeriesScreen(entry.toRoute<SeriesFiles>().series, { if (entry.isOnScreen()) navController.popBackStack() }, onQuery, onOpen)
            }
            composable<Orientation> { OrientationScreen() }
            composable<Evidence> { EvidenceScreen() }
        }
    }
}

private fun NavDestination.isIn(tab: TopTab) =
    hierarchy.any { it.hasRoute(tab.route::class) } || (tab == TopTab.ARCHIVE && hasRoute<SeriesFiles>())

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
    Text(text, maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = largest))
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
