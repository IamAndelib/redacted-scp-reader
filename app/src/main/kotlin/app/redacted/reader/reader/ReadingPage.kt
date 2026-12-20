package app.redacted.reader.reader

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.view.WindowCompat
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
) {
    val article = (state as? ReaderState.Shown)?.article
    var sheet by rememberSaveable { mutableStateOf<SheetTab?>(null) }
    PageTheme(settings.theme) {
        BarIconsFitThePage()
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                TopBar(article?.title ?: name, article?.classes?.firstOrNull(), onBack, if (article == null) null else ({ sheet = SheetTab.LIGHT }))
                when (state) {
                    ReaderState.Loading -> Loading()
                    is ReaderState.Problem -> ReadingProblem(state.kind, onBack, onRetry)
                    is ReaderState.Shown -> ArticleView(state.article, settings, onChange, onRefer, onWeb, onSite, sheet) { sheet = it }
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

/** The clock and the battery at the top of the phone stay readable when the page is light and the app dark. */
@Composable
private fun BarIconsFitThePage() {
    val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window, light) {
        val bars = WindowCompat.getInsetsController(window, view)
        val before = bars.isAppearanceLightStatusBars to bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = light
        bars.isAppearanceLightNavigationBars = light
        onDispose {
            bars.isAppearanceLightStatusBars = before.first
            bars.isAppearanceLightNavigationBars = before.second
        }
    }
}
