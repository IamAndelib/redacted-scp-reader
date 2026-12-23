package app.redacted.reader.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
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
    PageTheme(settings.theme) {
        LocalBarIcons.current.Follow()
        Surface(Modifier.fillMaxSize()) {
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
                        ArticleView(
                            now.article,
                            settings,
                            onChange,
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

@Composable
private fun Loading(waited: Boolean) = Declassifying(Modifier.fillMaxSize(), waited = waited)
