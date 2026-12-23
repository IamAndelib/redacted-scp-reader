package app.redacted.reader.original

import android.graphics.Bitmap
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.linkTarget
import java.io.ByteArrayInputStream

/**
 * Keeps a page to web addresses, keeps everyone but the wiki off the wiki's pages, sends links to files to the reader,
 * says whether the original itself is on screen ([onPage]: here, done) and when the page can't be reached.
 */
internal class PageGuard(
    private val start: String,
    /** What the app changes in every page, run as it shows and again when it is all there. */
    private val touches: String,
    private val onPage: (here: Boolean, done: Boolean) -> Unit,
    private val onFile: (String) -> Unit,
    private val onFailed: () -> Unit,
    private val onGone: () -> Unit,
    private val onNote: (PageNote) -> Unit,
    private val onShown: (url: String) -> Unit,
) : WebViewClient() {
    // The page didn't come, or the wiki answered with an error.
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
    override fun onPageCommitVisible(view: WebView, url: String) = view.evaluateJavascript(touches, null)

    // Again, for anything the page added after it showed.
    override fun onPageFinished(view: WebView, url: String) {
        onPage(isStart(url) && onWiki, true)
        if (!isMissing) onShown(url)
        view.evaluateJavascript(touches, null)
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
