package app.redacted.reader.original

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.linkTarget
import kotlin.math.abs
import kotlin.math.sign

/** A finger moves a program that is higher or wider than its frame, and the file around it once the program is at its end. */
@SuppressLint("ClickableViewAccessibility") // Touches are only looked at: the web view does everything with them itself.
internal fun WebView.keepsItsMoves() {
    var x = 0f
    var y = 0f
    setOnTouchListener { view, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> view.parent?.requestDisallowInterceptTouchEvent(view.canMove(0f, 1f) || view.canMove(0f, -1f))
            MotionEvent.ACTION_MOVE -> view.parent?.requestDisallowInterceptTouchEvent(view.canMove(x - event.x, y - event.y))
        }
        x = event.x
        y = event.y
        false
    }
}

/** Whether there is more of it towards where the finger pulls: the larger of the two ways counts. */
private fun View.canMove(right: Float, down: Float) =
    if (abs(right) > abs(down)) canScrollHorizontally(sign(right).toInt()) else canScrollVertically(sign(down).toInt())

/** Keeps a program in its frame and on the wiki's servers. */
internal class LiveGuard(private val onLink: (LinkTarget) -> Unit, private val onThere: () -> Unit, private val onLost: () -> Unit) :
    WebViewClient() {

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val onWiki = request.url.scheme == "https" && isWikiServer(request.url.host)
        // The wiki sends every frame on to the server of its files.
        if (onWiki && (request.isRedirect || !request.isForMainFrame)) return false
        if (request.isForMainFrame && request.hasGesture()) onLink(linkTarget(request.url.toString()))
        return true
    }

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
        if (request.url.scheme == "data" || isWikiServer(request.url.host)) null else refused()

    override fun onPageFinished(view: WebView, url: String) = onThere()

    // Unanswered, a crashed page takes the whole app with it.
    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        onLost()
        return true
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError?) {
        if (request.isForMainFrame) onLost()
    }

    override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
        if (request.isForMainFrame) onLost()
    }
}
