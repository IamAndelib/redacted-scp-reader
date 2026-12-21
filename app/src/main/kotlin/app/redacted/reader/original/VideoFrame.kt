package app.redacted.reader.original

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/** The address of a video's player: YouTube's without cookies, Vimeo's without tracking. Null for other sites. */
fun videoPlayer(site: String, id: String): String? = when (site) {
    "youtube" -> "https://www.youtube-nocookie.com/embed/$id?autoplay=1&rel=0"
    "vimeo" -> "https://player.vimeo.com/video/$id?autoplay=1&dnt=1"
    else -> null
}

/**
 * A video's own player, inside the page. The player is put in a frame of a small page of the app's own, as on a web
 * page: YouTube refuses to play for a page that doesn't say where it is.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VideoFrame(player: String, title: String, modifier: Modifier = Modifier) = AndroidView(
    factory = { context ->
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mediaPlaybackRequiresUserGesture = false
            settings.setSupportMultipleWindows(false)
            // The small page stays: "Watch on YouTube" would take it to the site, where cookies are set, and nothing
            // leaves for the browser. The player's own frame inside it does as it does.
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = request.isForMainFrame
            }
            webChromeClient = WebChromeClient()
            setBackgroundColor(android.graphics.Color.BLACK)
            val page = """<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width, initial-scale=1"><style>html,body{margin:0;height:100%;background:#000}iframe{display:block;border:0;width:100vw;height:56.25vw}</style></head>""" +
                """<body><iframe src="${player.escaped()}" title="${title.escaped()}" allow="autoplay; encrypted-media; picture-in-picture" referrerpolicy="strict-origin-when-cross-origin" allowfullscreen></iframe></body></html>"""
            loadDataWithBaseURL(HOME, page, "text/html", "utf-8", null)
        }
    },
    modifier = modifier,
    onRelease = { it.destroy() },
)

/** Where the small page says it is: the app's own name as an address, as YouTube asks of apps. */
private const val HOME = "https://app.redacted.reader/"

private fun String.escaped() = replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")
