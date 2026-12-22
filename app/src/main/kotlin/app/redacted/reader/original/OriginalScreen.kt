package app.redacted.reader.original

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.HazardYellow
import app.redacted.reader.designsystem.ReadingRoomGround
import app.redacted.reader.designsystem.css
import app.redacted.reader.model.Footnote
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.Span
import app.redacted.reader.model.linkTarget
import app.redacted.reader.model.siteOf
import app.redacted.reader.reader.BlockActions
import app.redacted.reader.reader.Declassifying
import app.redacted.reader.reader.FootnoteCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayInputStream
import kotlin.coroutines.resume

/** How long the page must be still before the pill comes back. */
private const val REST_MS = 700L

/** After this the page shows even if it is still loading something. */
private const val LONGEST_COVER_MS = 10_000L

/** How often the withheld part is looked for while the page comes in. */
private const val TRY_AGAIN_MS = 500L

/** Runs [script] in the page and gives back its answer, as JSON. */
private suspend fun WebView.ask(script: String): String = suspendCancellableCoroutine { answer ->
    evaluateJavascript(script) { if (answer.isActive) answer.resume(it) }
}

/**
 * A page of the web inside the app, so reading is never broken by a jump to the browser: the original of a file, or any
 * page a link leads to. Opened at a withheld part ([hint], one of the file's [hints]), it shows that part alone first
 * (Fragment), or the whole page at it (Source); ‹ › go through the file's withheld parts. A link to another file opens
 * it in the reader ([onFile]); [onShown] tells of every page that came up; ✕ and back return to where the reader was.
 */
@Composable
fun OriginalScreen(
    url: String,
    title: String,
    hint: String?,
    hints: List<String>,
    onFile: (String) -> Unit,
    onShown: (url: String) -> Unit = {},
    onClose: () -> Unit,
) {
    val shown by rememberUpdatedState(onShown)
    var failed by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var web by remember { mutableStateOf<WebView?>(null) }
    // A web view whose page crashed can't be used again: a new one is made in its place.
    var crashed by remember { mutableStateOf(false) }
    var generation by remember { mutableIntStateOf(0) }
    var note by remember { mutableStateOf<PageNote?>(null) }
    var moves by remember { mutableIntStateOf(0) }
    var resting by remember { mutableStateOf(true) }
    LaunchedEffect(moves) {
        if (moves == 0) return@LaunchedEffect
        resting = false
        delay(REST_MS)
        resting = true
    }
    var waitedLong by remember { mutableStateOf(false) }
    LaunchedEffect(url) {
        delay(LONGEST_COVER_MS)
        waitedLong = true
    }
    val label = stringResource(R.string.withheld_part)
    val color = remember { HazardYellow.css() }
    val ground = remember { ReadingRoomGround.css() }
    val parts = remember(hint, hints) {
        if (hint == null) {
            emptyList()
        } else if (hint in hints) {
            hints
        } else {
            listOf(hint)
        }
    }
    var part by rememberSaveable { mutableIntStateOf(parts.indexOf(hint).coerceAtLeast(0)) }
    var alone by rememberSaveable { mutableStateOf(true) }
    // Whether the original itself is on screen and finished: links can lead elsewhere inside this screen.
    var onOriginal by remember { mutableStateOf(true) }
    var ready by remember { mutableStateOf(false) }
    var marked by remember { mutableStateOf(false) }
    LaunchedEffect(onOriginal, ready, part, alone, failed) {
        val at = parts.getOrNull(part)
        marked = false
        // The wiki's page takes long to finish: the part is looked for while it comes in, until it is there.
        // The web view's own error page has finished too, and holds no part.
        while (onOriginal && at != null && !failed) {
            val found = web?.ask(partScript(at, label, color, alone, ground)) == "true"
            if (found) {
                marked = true
                break
            }
            // A part that isn't in the finished page shows the whole page.
            if (ready) {
                alone = false
                break
            }
            delay(TRY_AGAIN_MS)
        }
    }
    val host = remember(url) { siteOf(url).orEmpty() }
    BackHandler(onBack = onClose)
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(end = 16.dp),
                Arrangement.spacedBy(4.dp),
                Alignment.CenterVertically,
            ) {
                IconButton(onClose) { Glyph(Glyphs.CLOSE, stringResource(R.string.close)) }
                Text(title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Glyph(Glyphs.GLOBE, null, size = 14.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(host, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                key(generation) {
                    AndroidView(
                        factory = { context ->
                            WebView(context).apply {
                                lockDown()
                                webViewClient = Guard(
                                    url,
                                    onPage = { here, done ->
                                        onOriginal = here
                                        ready = here && done
                                    },
                                    onFile = onFile,
                                    onFailed = { failed = true },
                                    onGone = {
                                        crashed = true
                                        failed = true
                                    },
                                    onNote = { note = it },
                                    onShown = { shown(it) },
                                )
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView, newProgress: Int) {
                                        progress = newProgress / 100f
                                    }

                                    // No camera, microphone or anything else for pages.
                                    override fun onPermissionRequest(request: PermissionRequest) = request.deny()
                                }
                                // Any move of the page sets the pill aside until it rests.
                                setOnScrollChangeListener { _, _, _, _, _ -> moves++ }
                                web = this
                                loadUrl(encrypted(url))
                            }
                        },
                        // Unclipped, a web view still loading paints over the whole window: the bar went black, then white.
                        modifier = Modifier.fillMaxSize().clipToBounds(),
                        onRelease = { it.destroy() },
                    )
                }
                // The page stays covered while it comes in and finds its place; a page that never quite finishes shows anyway.
                if (!failed && progress < 1f && !waitedLong &&
                    !marked
                ) {
                    Surface(Modifier.fillMaxSize()) { Declassifying(Modifier.fillMaxSize()) }
                }
                PartPillAtBottom(parts.isNotEmpty() && onOriginal && resting && !failed) {
                    PartPill(alone, { alone = it }, part, parts.size, { part = it })
                }
                if (failed) {
                    Unreachable {
                        failed = false
                        ready = false
                        if (crashed) {
                            crashed = false
                            generation++
                        } else {
                            web?.reload()
                        }
                    }
                }
            }
        }
    }
    note?.let { PageNoteCard(it) { note = null } }
}

/** The app's footnote card for a footnote tapped in the page: the note as plain words, under its number. */
@Composable
private fun PageNoteCard(note: PageNote, onClose: () -> Unit) = FootnoteCard(
    note.number,
    words = "",
    note = note.note.takeIf { it.isNotBlank() }?.let { Footnote(note.number, listOf(Span.Text(it))) },
    actions = BlockActions(onLink = {}, onOpenOriginal = {}),
    onClose = onClose,
)

/** Without a connection: the original waits, the file itself is on the phone. */
@Composable
private fun Unreachable(onRetry: () -> Unit) = Surface(Modifier.fillMaxSize()) {
    Column(Modifier.padding(32.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Glyph(Glyphs.WARNING, null, size = 36.dp)
        Text(
            stringResource(R.string.unreachable),
            Modifier.semantics { heading() },
            fontFamily = FactFont,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
        Text(stringResource(R.string.unreachable_why), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Button(onRetry, Modifier.heightIn(min = 48.dp)) {
            Glyph(Glyphs.AGAIN, null, size = 16.dp)
            Text(stringResource(R.string.try_again), Modifier.padding(start = 8.dp))
        }
    }
}

/** What a page may do here: run its own scripts and nothing more. */
@SuppressLint("SetJavaScriptEnabled")
private fun WebView.lockDown() = settings.run {
    // The wiki's folds and tabs need their scripts; the page gets no way into the app (no JavaScript interface).
    javaScriptEnabled = true
    domStorageEnabled = false
    allowFileAccess = false
    allowContentAccess = false
    setGeolocationEnabled(false)
    // A picture linked by http is asked for over https by the page's touches (PAGE_TOUCHES).
    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
    setSupportMultipleWindows(false)
    javaScriptCanOpenWindowsAutomatically = false
}

/**
 * Keeps a page to web addresses, keeps everyone but the wiki off the wiki's pages, sends links to files to the reader,
 * says whether the original itself is on screen ([onPage]: here, done) and when the page can't be reached.
 */
private class Guard(
    private val start: String,
    private val onPage: (here: Boolean, done: Boolean) -> Unit,
    private val onFile: (String) -> Unit,
    private val onFailed: () -> Unit,
    private val onGone: () -> Unit,
    private val onNote: (PageNote) -> Unit,
    private val onShown: (url: String) -> Unit,
) : WebViewClient() {
    // The wiki answered, but not with this page.
    @Volatile private var isMissing = false

    // From the page's own request on, which comes before anything the page asks for; not from when it says it
    // started, which can come after.
    @Volatile private var onWiki = isWikiServer(start.toUri().host)

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        // A frame inside the page stays in its frame, over https only: it never moves the page or opens the reader.
        if (!request.isForMainFrame) return !request.url.scheme.equals("https", ignoreCase = true)
        pageNote(request.url.toString())?.let {
            onNote(it)
            return true
        }
        if (request.url.scheme?.lowercase() !in setOf("http", "https")) return true
        val file = fileToOpen(request.url.toString(), start)
        when {
            file != null -> onFile(file)
            request.url.scheme.equals("http", ignoreCase = true) -> view.loadUrl(encrypted(request.url.toString()))
            else -> return false
        }
        return true
    }

    /** Whether [url] is the original itself, whatever part of it the address points to. */
    private fun isStart(url: String) = url.substringBefore('#') == start.substringBefore('#') ||
        (linkTarget(url) as? LinkTarget.File)?.slug.let { it != null && it == (linkTarget(start) as? LinkTarget.File)?.slug }

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) = onPage(isStart(url), false)

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        if (request.isForMainFrame) {
            onWiki = isWikiServer(request.url.host)
            isMissing = false
        }
        return if (onWiki && !request.isForMainFrame && !isWikiServer(request.url.host)) {
            WebResourceResponse("text/plain", "utf-8", 403, "Not from the wiki", emptyMap(), ByteArrayInputStream(ByteArray(0)))
        } else {
            null
        }
    }

    // Before the cover lifts: the page shows fitted from the start.
    override fun onPageCommitVisible(view: WebView, url: String) = view.evaluateJavascript(PAGE_TOUCHES, null)

    // Again, for anything the page added after it showed.
    override fun onPageFinished(view: WebView, url: String) {
        onPage(isStart(url) && onWiki, true)
        if (!isMissing) onShown(url)
        view.evaluateJavascript(PAGE_TOUCHES, null)
    }

    // Unanswered, a crashed page takes the whole app with it.
    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        onGone()
        return true
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
        if (request.isForMainFrame) {
            isMissing = true
            onFailed()
        }
    }

    override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
        if (request.isForMainFrame) isMissing = true
    }
}
