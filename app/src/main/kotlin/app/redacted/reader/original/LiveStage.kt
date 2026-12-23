package app.redacted.reader.original

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.linkTarget
import app.redacted.reader.model.sourceUrl
import app.redacted.reader.reader.Declassifying
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sign

/** How often the program's page is asked how high it is. */
private const val LOOK_MS = 500L
private const val FIRST_HIGH = 200
private const val LEAST_HIGH = 120

/** At most so much of the screen, so that the page around it can always be reached. */
private const val MOST_OF_SCREEN = 0.8f

/** How high the page is: all of it when it is higher than its frame, else what is in it. */
private const val HOW_HIGH = "(function(){var d=document.documentElement,b=document.body;if(!b)return 0;" +
    "if(d.scrollHeight>innerHeight)return d.scrollHeight;var s=getComputedStyle(b);" +
    "return Math.ceil(b.offsetHeight+parseFloat(s.marginTop)+parseFloat(s.marginBottom));})()"

/**
 * A program of the author's, in the frame with the address [frame]: it runs in its place, as high as it needs. It gets
 * nothing but the wiki's servers and leaves nothing on the phone. Links go to [onLink] like every other link of the file.
 */
@Composable
internal fun LiveStage(frame: String, onLink: (LinkTarget) -> Unit, onLost: () -> Unit) {
    val follow by rememberUpdatedState(onLink)
    val lose by rememberUpdatedState(onLost)
    val most = (LocalConfiguration.current.screenHeightDp * MOST_OF_SCREEN).toInt()
    var high by rememberSaveable { mutableIntStateOf(FIRST_HIGH) }
    var web by remember { mutableStateOf<WebView?>(null) }
    var there by remember { mutableStateOf(false) }
    LaunchedEffect(web, there, most) {
        val height = LiveHeight(high, LEAST_HIGH, most)
        while (there) {
            web?.ask(HOW_HIGH)?.toIntOrNull()?.let(height::ask)
            high = height.now
            delay(LOOK_MS)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { web?.onPause() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { web?.onResume() }
    Box(Modifier.fillMaxWidth().height(high.dp)) {
        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    lockDown()
                    // Some keep how far the reader got; it goes again with the program.
                    settings.domStorageEnabled = true
                    webViewClient = LiveGuard({ follow(it) }, onThere = { there = true }, onLost = { lose() })
                    webChromeClient = object : WebChromeClient() {
                        override fun onPermissionRequest(request: PermissionRequest) = request.deny()
                    }
                    keepsItsMoves()
                    web = this
                    loadUrl(sourceUrl(frame.removePrefix("/")))
                }
            },
            // Unclipped, a web view still loading paints over the whole window.
            modifier = Modifier.matchParentSize().clipToBounds(),
            onRelease = {
                it.destroy()
                WebStorage.getInstance().deleteAllData()
            },
        )
        if (!there) Surface(Modifier.matchParentSize()) { Declassifying(Modifier.matchParentSize()) }
    }
}

/** A finger moves a program that is higher or wider than its frame, and the file around it once the program is at its end. */
@SuppressLint("ClickableViewAccessibility") // Touches are only looked at: the web view does everything with them itself.
private fun WebView.keepsItsMoves() {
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
private class LiveGuard(private val onLink: (LinkTarget) -> Unit, private val onThere: () -> Unit, private val onLost: () -> Unit) :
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
