package app.redacted.reader.reader

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.redacted.reader.R
import app.redacted.reader.WebPage
import app.redacted.reader.archive.LocalStacks
import app.redacted.reader.archive.name
import app.redacted.reader.model.Block
import app.redacted.reader.model.PROPOSALS
import app.redacted.reader.model.framedSounds
import app.redacted.reader.model.pageName
import app.redacted.reader.model.pageWith
import app.redacted.reader.model.sourceUrl

/** A file: its summary in a folder, then its text. [shown] is the screen's own coming and going, [from] where its
 * folder comes from. */
@Composable
fun ReaderScreen(
    slug: String,
    stage: Stage,
    shown: Transition<EnterExitState>,
    from: Rect?,
    onRead: () -> Unit,
    onBack: () -> Unit,
    /** Opens another file, at its [summary] when there is a choice to make: to go on in it, or to start again. */
    onOpen: (slug: String, summary: Boolean) -> Unit,
    onSite: () -> Unit,
    /** Opens a page of the web inside the app. */
    onWeb: (WebPage) -> Unit,
    /** Opens a video in the viewing room; the last two are the original's address and title, for a feed that can't play in apps. */
    onFootage: (site: String, id: String, name: String, original: String, title: String) -> Unit = { _, _, _, _, _ -> },
) {
    val viewModel = hiltViewModel<ReaderViewModel, ReaderViewModel.Factory> { it.create(slug) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val stacks by viewModel.stacks.collectAsStateWithLifecycle()
    val original = stringResource(R.string.original_of)
    val copyFrom by viewModel.copyFrom.collectAsStateWithLifecycle()
    // Not kept when Android closes the app, nor when the file gets longer: then its place is on the record.
    var fromStart by remember { mutableStateOf(false) }
    var paper by remember { mutableStateOf(Rect.Zero) }
    val grown = animateFloatAsState(if (stage == Stage.READING) 1f else 0f, tween(GROW, easing = Arrive), label = "page")
    val opening by remember { derivedStateOf { grown.value < 1f } }
    val reading by remember { derivedStateOf { grown.value > 0f } }
    val declassifying by viewModel.declassifying.collectAsStateWithLifecycle()
    val known = stacks ?: LocalStacks.current
    val name = known.file(slug).name
    val night = settings.nightLayer()
    CompositionLocalProvider(LocalStacks provides known, LocalDeclassifying provides declassifying, LocalNightLayer provides night) {
        if (opening) {
            OpeningScreen(slug, state, shown, onRead, onBack, viewModel::load, from, copyFrom, onStart = {
                fromStart = true
                onRead()
            }) { paper = it }
        }
        // Without the settings the page would show up in the wrong color first.
        settings?.takeIf { reading }?.let { chosen ->
            Box(Modifier.fillMaxSize().growFrom({ paper }, { grown.value })) {
                ReadingPage(
                    name,
                    state,
                    chosen,
                    viewModel::change,
                    onBack,
                    viewModel::load,
                    { if (it == PROPOSALS) onOpen(it, false) else viewModel.refer(it) },
                    { url -> onWeb(WebPage(url, pageName(url))) },
                    onSite,
                    onOriginal = { hint -> onWeb(originalAt(hint, slug, state.blocks, original.format(name))) },
                    onVideo = { video, title -> onFootage(video.site, video.id, title, sourceUrl(slug), original.format(name)) },
                    onRetrieve = {
                        fromStart = false
                        viewModel.retrieve()
                    },
                    fromStart = fromStart,
                    onReached = viewModel::reached,
                )
            }
        }
        Reference(viewModel, slug, onOpen)
    }
}

/** The card about the file that a link in the file [from] leads to. */
@Composable
private fun Reference(viewModel: ReaderViewModel, from: String, onOpen: (slug: String, summary: Boolean) -> Unit) {
    val reference by viewModel.reference.collectAsStateWithLifecycle()
    reference?.let {
        CrossReference(
            it,
            from = from,
            onAccess = {
                viewModel.followReference()
                onOpen(it.slug, (it.state as? ReaderState.Shown)?.resume != null)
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

/** The original of the file [slug], opened at the withheld part [hint]. */
private fun originalAt(hint: String?, slug: String, blocks: List<Block>, title: String): WebPage {
    val page = pageWith(hint, blocks)
    val sounds = framedSounds(blocks)
    return WebPage(sourceUrl(slug, page.part), title, hint, page.withheld, sounds.map { it.url }, sounds.map { it.frame })
}

private val ReaderState.blocks get() = (this as? ReaderState.Shown)?.article?.blocks.orEmpty()
