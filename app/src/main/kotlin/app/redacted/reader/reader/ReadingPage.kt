package app.redacted.reader.reader

import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.redacted.reader.R
import app.redacted.reader.designsystem.PageTheme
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
) {
    val article = (state as? ReaderState.Shown)?.article
    var sheet by rememberSaveable { mutableStateOf<SheetTab?>(null) }
    // Hidden while reading on; a tap in the middle of the page brings them back.
    var bars by rememberSaveable { mutableStateOf(true) }
    PageTheme(settings.theme) {
        LocalBarIcons.current.Follow()
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                AnimatedVisibility(bars || article == null, enter = expandVertically(), exit = shrinkVertically()) {
                    TopBar(article?.title ?: name, article?.classes?.firstOrNull(), onBack, if (article == null) null else ({ sheet = SheetTab.LIGHT }))
                }
                when (state) {
                    ReaderState.Loading -> Loading()
                    is ReaderState.Problem -> ReadingProblem(state.kind, onBack, onRetry)
                    is ReaderState.Shown -> ArticleView(state.article, settings, onChange, onRefer, onWeb, onSite, sheet, onOriginal = onOriginal, bars = bars, onBars = { bars = it }) { sheet = it }
                }
            }
        }
    }
}

@Composable
private fun Loading() {
    val label = stringResource(R.string.loading)
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        CircularProgressIndicator(Modifier.semantics { contentDescription = label })
    }
}
