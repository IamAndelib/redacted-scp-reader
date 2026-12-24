package app.redacted.reader.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.redacted.reader.designsystem.PageTheme
import app.redacted.reader.model.Block
import app.redacted.reader.model.ReaderSettings

/** The text of a file, in the colors the reader picked, with the edge of its folder at the top. */
@Composable
fun ReadingPage(
    name: String,
    state: ReaderState,
    settings: ReaderSettings,
    onChange: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onRefer: (slug: String) -> Unit,
    onWeb: (url: String) -> Unit,
    onSite: () -> Unit,
    onOriginal: (hint: String?) -> Unit = {},
    onVideo: (Block.Video, name: String) -> Unit = { _, _ -> },
    onRetrieve: suspend () -> Unit = {},
    /** From its start, even when there is a place to go on at. */
    fromStart: Boolean = false,
    onReached: (ReachedPlace) -> Unit = {},
) {
    val steady = state.steady()
    val now = steady.now
    val article = (now as? ReaderState.Shown)?.article
    var sheet by rememberSaveable { mutableStateOf<SheetTab?>(null) }
    // Hidden while reading on; a tap in the middle of the page brings them back.
    var bars by rememberSaveable { mutableStateOf(true) }
    // What a held slider is at: shown at once, and saved when it is let go.
    var tried by remember { mutableStateOf<ReaderSettings?>(null) }
    // An earlier value may arrive while the next is still tried.
    LaunchedEffect(settings) { if (tried == settings) tried = null }
    val shown = tried ?: settings
    val save: SettingsChange = { change ->
        val from = tried
        // The next change builds on this one, saved by then or not. Back to where it was, nothing new will come from the saved settings.
        if (from != null) tried = change(from).takeIf { it != settings }
        onChange { change(from ?: it) }
    }
    val night = shown.nightLayer()
    PageTheme(shown.theme) {
        LocalBarIcons.current.Follow(dimmed = night != NightLayer.None)
        Surface(Modifier.fillMaxSize().under(night)) {
            Column(Modifier.safeDrawingPadding()) {
                AnimatedVisibility(bars || article == null, enter = expandVertically(), exit = shrinkVertically()) {
                    TopBar(
                        article?.title ?: name,
                        article?.classes?.firstOrNull(),
                        onBack,
                        if (article == null) null else ({ sheet = SheetTab.LIGHT }),
                    )
                }
                when (now) {
                    ReaderState.Loading -> Loading(steady.waited)

                    is ReaderState.Problem -> ReadingProblem(now.kind, onRetry)

                    // Another version has other rows: what Android kept of the old one's place doesn't count for it.
                    is ReaderState.Shown -> key(now.version) {
                        val style = remember(shown) { shown.pageStyle() }
                        CompositionLocalProvider(LocalPageStyle provides style, LocalNightLayer provides night) {
                            ArticleView(
                                now.article,
                                shown,
                                save,
                                { change -> tried = change(tried ?: settings) },
                                onRefer,
                                onWeb,
                                onSite,
                                sheet,
                                onOriginal = onOriginal,
                                onVideo = onVideo,
                                onRetrieve = onRetrieve,
                                bars = bars,
                                onBars = { bars = it },
                                resume = if (fromStart) null else now.resume,
                                onReached = onReached,
                            ) { sheet = it }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Loading(waited: Boolean) = Declassifying(Modifier.fillMaxSize(), waited = waited)
