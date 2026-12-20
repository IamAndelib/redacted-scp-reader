package app.redacted.reader.reader

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.redacted.reader.R
import app.redacted.reader.model.fileName

/** A file: its summary in a folder, then its text. [shown] is the screen's own coming and going. */
@Composable
fun ReaderScreen(
    slug: String,
    stage: Stage,
    shown: Transition<EnterExitState>,
    onRead: () -> Unit,
    onBack: () -> Unit,
    onOpen: (slug: String) -> Unit,
    onSite: () -> Unit,
) {
    val viewModel = hiltViewModel<ReaderViewModel, ReaderViewModel.Factory> { it.create(slug) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val reference by viewModel.reference.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var paper by remember { mutableStateOf(Rect.Zero) }
    val grown = animateFloatAsState(if (stage == Stage.READING) 1f else 0f, tween(GROW, easing = Arrive), label = "page")
    val opening by remember { derivedStateOf { grown.value < 1f } }
    val reading by remember { derivedStateOf { grown.value > 0f } }
    if (opening) OpeningScreen(slug, state, shown, onRead, onBack, viewModel::load) { paper = it }
    // Without the settings the page would show up in the wrong color first.
    val known = settings
    if (reading && known != null) {
        Box(Modifier.fillMaxSize().growFrom({ paper }, { grown.value })) {
            ReadingPage(
                fileName(slug),
                state,
                known,
                viewModel::change,
                onBack,
                viewModel::load,
                viewModel::refer,
                context::openInBrowser,
                onSite,
            )
        }
    }
    reference?.let {
        CrossReference(
            it,
            from = slug,
            onAccess = {
                viewModel.followReference()
                onOpen(it.slug)
            },
            onRetry = { viewModel.refer(it.slug) },
            onClose = viewModel::closeReference,
        )
    }
}

/** The page starts as large as the summary and grows until it fills the screen. */
private fun Modifier.growFrom(start: () -> Rect, grown: () -> Float) = drawWithContent {
    val part = grown()
    if (part >= 1f) return@drawWithContent drawContent()
    val now = lerp(start(), size.toRect(), part)
    clipRect(now.left, now.top, now.right, now.bottom) { this@drawWithContent.drawContent() }
}


private fun Context.openInBrowser(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.no_browser, Toast.LENGTH_LONG).show()
    }
}
