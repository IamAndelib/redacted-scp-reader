package app.redacted.reader

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.redacted.reader.archive.ProposalsScreen
import app.redacted.reader.model.Block
import app.redacted.reader.model.PROPOSALS
import app.redacted.reader.model.pageName
import app.redacted.reader.original.OriginalScreen
import app.redacted.reader.original.OutsideViewModel
import app.redacted.reader.query.QueryScreen
import app.redacted.reader.reader.LocalBarIcons
import app.redacted.reader.reader.ReaderScreen
import app.redacted.reader.reader.Stage
import app.redacted.reader.room.FootageScreen
import app.redacted.reader.room.GrowingStills
import app.redacted.reader.room.StillRoute
import kotlinx.serialization.Serializable

/** Everything with the tab bar. */
@Serializable data object Tabs

@Serializable data object Site

@Serializable data object Archive

/** One series of the archive, counted from 0. */
@Serializable data class SeriesFiles(val series: Int)

/** The files opened last, all of them. */
@Serializable data object LastOpened

/** The list of the files that claim the number 001. */
@Serializable data object NumberOne

/** The joke files. */
@Serializable data object JokeFiles

/** Looking for a file, over the whole screen. */
@Serializable data object Query

@Serializable data object Orientation

@Serializable data object Evidence

/**
 * One file, over the whole screen. With [summary], it opens at its folder, which comes out of [from]: the left, top, right
 * and bottom of what was tapped, if that is known.
 */
@Serializable data class ReadFile(val slug: String, val summary: Boolean = false, val from: List<Float> = emptyList())

/** A file opened at its folder, from the place [from] on the screen; one of another wiki as that wiki's page. */
internal fun fileOf(slug: String, from: Rect?): Any = when {
    '/' in slug -> "https://$slug".let { WebPage(it, pageName(it)) }
    slug == PROPOSALS -> NumberOne
    else -> folderOf(slug, from)
}

/** A file at its text, or at its [summary]. */
internal fun reading(slug: String, summary: Boolean = false): Any = if (slug == PROPOSALS) NumberOne else ReadFile(slug, summary)

/** A file opened at its folder, from the place [from] on the screen. */
private fun folderOf(slug: String, from: Rect?) = ReadFile(slug, summary = true, from?.run { listOf(left, top, right, bottom) }.orEmpty())

private fun ReadFile.place(): Rect? = from.takeIf { it.size == 4 }?.let { (left, top, right, bottom) -> Rect(left, top, right, bottom) }

/** A video in the viewing room; [original] and [title] open the wiki's page when it can't play in apps. */
@Serializable data class Footage(val site: String, val id: String, val name: String, val original: String, val title: String)

/**
 * A page of the web, inside the app: a file's original, opened at [hint] among its withheld parts [hints], or wherever a
 * link leads.
 */
@Serializable data class WebPage(
    val url: String,
    val title: String,
    val hint: String? = null,
    val hints: List<String> = emptyList(),
    /** The file's sounds, and in the same order the frames of the original they stand in. */
    val sounds: List<String> = emptyList(),
    val frames: List<String> = emptyList(),
)

private const val STAGE = "stage"

/** Whether this is a file whose folder is still on screen. The folder moves by itself, so the screens stay in place. */
internal fun NavBackStackEntry.showsFolder(): Boolean =
    destination.hasRoute<ReadFile>() && savedStateHandle[STAGE] ?: startStage() == Stage.SUMMARY

private fun NavBackStackEntry.startStage() = if (toRoute<ReadFile>().summary) Stage.SUMMARY else Stage.READING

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
                    onQuery = { navController.go(entry, Query) },
                    onResume = { navController.go(entry, reading(it)) },
                    onOpen = { slug, from -> navController.go(entry, fileOf(slug, from)) },
                )
            }
            composable<Query> { entry ->
                QueryScreen(
                    onOpen = { slug, from -> navController.go(entry, fileOf(slug, from)) },
                    onBack = { navController.back(entry) },
                )
            }
            composable<NumberOne> { entry ->
                ProposalsScreen({ navController.back(entry) }, { navController.go(entry, Query) }) { slug, from ->
                    navController.go(entry, fileOf(slug, from))
                }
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
                            onBack = { navController.back(entry) },
                            onOpen = { slug, summary -> navController.go(entry, reading(slug, summary)) },
                            onSite = { if (entry.isOnScreen()) navController.popBackStack(Tabs, inclusive = false) },
                            onWeb = { navController.go(entry, it) },
                            onFootage = { site, id, name, original, title ->
                                navController.go(entry, Footage(site, id, name, original, title))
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
                        onOriginal = { navController.go(entry, WebPage(footage.original, footage.title)) },
                        onClose = { navController.back(entry) },
                    )
                }
            }
            composable<WebPage> { entry ->
                val page = entry.toRoute<WebPage>()
                val outside = hiltViewModel<OutsideViewModel>()
                OriginalScreen(
                    page.url,
                    page.title,
                    page.hint,
                    page.hints,
                    page.sounds.zip(page.frames, Block::Sound),
                    onFile = { navController.go(entry, reading(it)) },
                    onShown = outside::shown,
                    onClose = { navController.back(entry) },
                )
            }
        }
    }
}

/** Opens [route] from the screen [entry], if that isn't leaving already. */
internal fun NavController.go(entry: NavBackStackEntry, route: Any) {
    if (entry.isOnScreen()) navigate(route)
}

/** Leaves the screen [entry], once however often it is asked. */
internal fun NavController.back(entry: NavBackStackEntry) {
    if (entry.isOnScreen()) popBackStack()
}

/** False while this screen is leaving, so a second quick tap does nothing. */
internal fun NavBackStackEntry.isOnScreen() = lifecycle.currentState == Lifecycle.State.RESUMED
