package app.redacted.reader.reader

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.redacted.reader.designsystem.BookFont
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.R
import app.redacted.reader.designsystem.OnClassColor
import app.redacted.reader.designsystem.fill
import app.redacted.reader.model.Article
import app.redacted.reader.model.CreditRole
import app.redacted.reader.model.LinkTarget

/** Lines longer than this are hard to follow, so wide screens keep a margin. */
private val WidestText = 640.dp

/** A file: its summary in a folder, then its text. [shown] is the screen's own coming and going. */
@Composable
fun ReaderScreen(
    slug: String,
    stage: Stage,
    shown: Transition<EnterExitState>,
    onRead: () -> Unit,
    onBack: () -> Unit,
    onOpen: (slug: String) -> Unit,
) {
    val viewModel = hiltViewModel<ReaderViewModel, ReaderViewModel.Factory> { it.create(slug) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val reference by viewModel.reference.collectAsStateWithLifecycle()
    var paper by remember { mutableStateOf(Rect.Zero) }
    val grown by animateFloatAsState(if (stage == Stage.READING) 1f else 0f, tween(GROW, easing = Arrive), label = "page")
    if (grown < 1f) OpeningScreen(slug, state, shown, onRead, onBack, viewModel::load) { paper = it }
    if (grown > 0f) {
        Surface(Modifier.fillMaxSize().growFrom({ paper }, { grown })) {
            Column(Modifier.safeDrawingPadding()) {
                TopBar((state as? ReaderState.Shown)?.article, onBack)
                when (val now = state) {
                    ReaderState.Loading -> Loading()
                    is ReaderState.Shown -> ArticleText(now.article, viewModel::refer)
                    is ReaderState.Problem -> Problem(now.kind, onBack, viewModel::load)
                }
            }
        }
    }
    reference?.let {
        CrossReference(
            it,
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

/** In the color of the object class, like the edge of a folder. */
@Composable
private fun TopBar(article: Article?, onBack: () -> Unit) {
    val objectClass = article?.classes?.firstOrNull()?.main
    val colors = MaterialTheme.colorScheme
    val ink = if (objectClass == null) colors.onSurface else OnClassColor
    Row(
        Modifier.fillMaxWidth().background(objectClass?.fill ?: colors.surfaceContainer).heightIn(min = 56.dp)
            .padding(horizontal = 8.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        IconButton(onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), tint = ink) }
        if (objectClass != null) Text(objectClass.name, color = ink, fontFamily = FactFont)
    }
}

@Composable
private fun Loading() {
    val label = stringResource(R.string.loading)
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        CircularProgressIndicator(Modifier.semantics { contentDescription = label })
    }
}

@Composable
private fun Problem(kind: ProblemKind, onBack: () -> Unit, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Text(stringResource(kind.message), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        if (kind == ProblemKind.NOT_FOUND) {
            Button(onBack) { Text(stringResource(R.string.back)) }
        } else {
            Button(onRetry) { Text(stringResource(R.string.try_again)) }
        }
    }
}

@Composable
private fun ArticleText(article: Article, onRefer: (slug: String) -> Unit) {
    val context = LocalContext.current
    val actions = remember(article, context) {
        BlockActions(
            onLink = { target ->
                when (target) {
                    is LinkTarget.File -> onRefer(target.slug)
                    is LinkTarget.Web -> context.openInBrowser(target.url)
                    LinkTarget.None -> Unit
                }
            },
            onOpenOriginal = { context.openInBrowser(article.sourceUrl) },
        )
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        rememberReadingPlace(),
        PaddingValues(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val width = Modifier.widthIn(max = WidestText).fillMaxWidth()
        item(key = "title") {
            Text(
                article.title,
                width.semantics { heading() },
                fontFamily = BookFont,
                style = MaterialTheme.typography.headlineLarge,
            )
        }
        itemsIndexed(article.blocks, key = { index, _ -> index }) { _, block -> BlockView(block, actions, width) }
        item(key = "end") { EndOfFile(article, context::openInBrowser, width) }
    }
}

/** Who wrote it, where it comes from and its license: showing them is a condition of using the text. */
@Composable
private fun EndOfFile(article: Article, onWeb: (url: String) -> Unit, modifier: Modifier) {
    Column(modifier, Arrangement.spacedBy(8.dp)) {
        HorizontalDivider(Modifier.padding(vertical = 16.dp))
        Text(
            stringResource(R.string.end_of_file),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontFamily = FactFont,
            style = MaterialTheme.typography.labelMedium,
        )
        if (article.credits.isEmpty()) UnnamedAuthor()
        article.credits.groupBy { it.role }.forEach { (role, credits) ->
            val label = when (role) {
                CreditRole.AUTHOR -> R.string.written_by
                CreditRole.REWRITE -> R.string.rewritten_by
                CreditRole.TRANSLATOR -> R.string.translated_by
                CreditRole.MAINTAINER, CreditRole.SUBMITTER -> R.string.kept_by
            }
            Text(stringResource(label, credits.joinToString { it.name }))
        }
        TextButton({ onWeb(article.sourceUrl) }, contentPadding = PaddingValues(0.dp)) {
            Text(stringResource(R.string.read_on_wiki))
        }
        TextButton({ onWeb(licenseUrl(article.license)) }, contentPadding = PaddingValues(0.dp)) {
            Text(stringResource(R.string.license, article.license))
        }
    }
}

/** A redacted name, and in plain words why: it must never look as if the app hid it. */
@Composable
private fun UnnamedAuthor() {
    Row(
        Modifier.clearAndSetSemantics {},
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.written_by, "").trim())
        Box(Modifier.size(width = 112.dp, height = 18.dp).background(MaterialTheme.colorScheme.onSurface))
    }
    Text(
        stringResource(R.string.no_author),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** `CC BY-SA 3.0` is explained at `…/licenses/by-sa/3.0/`. */
private fun licenseUrl(license: String): String {
    val (kind, version) = license.removePrefix("CC ").lowercase().split(" ")
    return "https://creativecommons.org/licenses/$kind/$version/"
}

private fun Context.openInBrowser(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.no_browser, Toast.LENGTH_LONG).show()
    }
}
