package app.redacted.reader.original

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.redacted.reader.designsystem.ViewerGround
import app.redacted.reader.designsystem.css
import app.redacted.reader.model.Block
import app.redacted.reader.room.Deck
import app.redacted.reader.room.Feed
import app.redacted.reader.room.Player
import org.json.JSONException
import org.json.JSONObject

/** The address of a video's player: YouTube's without cookies, Vimeo's without tracking, both without their own controls. */
internal fun videoPlayer(site: String, id: String): String? = when (site) {
    Block.Video.YOUTUBE -> "https://www.youtube-nocookie.com/embed/$id?autoplay=1&controls=0&rel=0&playsinline=1&enablejsapi=1&origin=$HOME"
    Block.Video.VIMEO -> "https://player.vimeo.com/video/$id?autoplay=1&controls=0&dnt=1"
    else -> null
}

/** How long a feed may take to answer before it counts as lost. */
private const val ANSWER_MS = 20_000L

/** How often the deck asks the feed's page for news. */
private const val NEWS_MS = 250L

/**
 * A feed from YouTube or Vimeo, played by the site's own player in a small page of the app's, and driven by the [Deck]
 * through the messages both players take from the page around them. The page has no way into the app: the deck asks it
 * for news a few times a second, and only the app's own page answers, never the player's frame.
 */
internal class WebFeed(private val site: String, private val player: String) : Player {
    private var view: WebView? = null

    /** Goes up when the web view must be made anew: after its renderer crashed, a dead view can't load again. */
    var generation by mutableIntStateOf(0)
        private set
    private val main = Handler(Looper.getMainLooper())
    private val giveUp = Runnable { deck?.lost(canPlayHere = true) }
    private val ask: Runnable = Runnable {
        view?.evaluateJavascript("window.rd&&rd.news()") { news ->
            deck?.let { hear(it, news, onAnswer = { main.removeCallbacks(giveUp) }) }
        }
        main.postDelayed(ask, NEWS_MS)
    }
    var deck: Deck? = null

    override fun play() = call("rd.play()")
    override fun pause() = call("rd.pause()")
    override fun seekTo(ms: Long) = call("rd.seek($ms)")
    override fun reload() {
        view?.let(::load) ?: generation++
    }

    /** The player's renderer is gone: the feed is lost, and Retry builds a new web view. */
    fun crashed() {
        detach()
        deck?.lost(canPlayHere = true)
    }

    private fun call(script: String) {
        view?.evaluateJavascript(script, null)
    }

    fun attach(view: WebView) {
        this.view = view
        load(view)
        main.postDelayed(ask, NEWS_MS)
    }

    fun detach() {
        main.removeCallbacks(giveUp)
        main.removeCallbacks(ask)
        view = null
    }

    private fun load(view: WebView) {
        main.removeCallbacks(giveUp)
        main.postDelayed(giveUp, ANSWER_MS)
        view.loadDataWithBaseURL("$HOME/", page(site, player), "text/html", "utf-8", null)
    }
}

/**
 * What a feed's page answered when asked for news: how long the recording is and how far it is, in seconds, and what
 * happened since it was last asked (ready, ended, lost, refused: the owner doesn't let it play in apps).
 */
internal fun hear(deck: Deck, news: String, onAnswer: () -> Unit = {}) {
    if (news.isBlank() || news == "null") return
    val said = try {
        JSONObject(news)
    } catch (_: JSONException) {
        return
    }
    val length = (said.optDouble("len", 0.0) * 1000).toLong()
    val events = said.optJSONArray("events")
    for (i in 0 until (events?.length() ?: 0)) {
        when (events!!.optString(i)) {
            "ready" -> {
                onAnswer()
                deck.ready(length)
            }

            "ended" -> deck.ended()

            "lost" -> deck.lost(canPlayHere = true).also { onAnswer() }

            "refused" -> deck.lost(canPlayHere = false).also { onAnswer() }
        }
    }
    deck.progress((said.optDouble("at", 0.0) * 1000).toLong(), length)
}

/**
 * The feed on the stage. Its small page stays where it is: "Watch on YouTube" would take it to the site, where cookies
 * are set, and nothing leaves for the browser. The player's own frame inside it does as it does.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun WebFeedStage(feed: WebFeed, modifier: Modifier = Modifier) = key(feed.generation) {
    var view by remember { mutableStateOf<WebView?>(null) }
    DisposableEffect(feed) { onDispose { feed.detach() } }
    // Away from the screen, the recording pauses, and the web view rests.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        feed.deck?.let { if (it.feed == Feed.PLAYING) it.toggle() }
        view?.onPause()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { view?.onResume() }
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.mediaPlaybackRequiresUserGesture = false
                settings.setSupportMultipleWindows(false)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = request.isForMainFrame

                    // Unanswered, a crashed renderer takes the whole app with it.
                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                        view.giveUpFocus()
                        feed.crashed()
                        return true
                    }
                }
                webChromeClient = WebChromeClient()
                setBackgroundColor(ViewerGround.toArgb())
                quietPlayers(this)
                feed.attach(this)
                view = this
            }
        },
        // Unclipped, a web view still loading paints over the whole window: the room's bar went missing.
        modifier = modifier.clipToBounds(),
        onRelease = {
            it.destroy()
            forgetCookies()
        },
    )
}

/** Where the small page says it is: the app's own name as an address, as YouTube asks of apps. */
private const val HOME = "https://app.redacted.reader"

/**
 * The small page: the player in a frame, and a few lines that pass the deck's wishes to it and keep its news till asked. YouTube's
 * player speaks once told the page is listening; Vimeo's once asked for each kind of news. YouTube's errors 101 and 150
 * mean the owner doesn't let it play outside YouTube. The frame's height comes from its width, as the stage is 16:9: a
 * web view first laid out with no height reads 100vh as 0, and the video then plays unseen. The page must not hide its
 * overflow: with overflow:hidden on html and body, Chromium drew nothing of the player's frame (seen on a phone with
 * WebView 159 and on the emulator), and the video played unseen too. Only the player's own frame is listened to.
 */
@Suppress("ktlint:standard:max-line-length") // The page, kept as the browser reads it.
private fun page(site: String, player: String): String {
    val bridge = if (site == Block.Video.YOUTUBE) YOUTUBE_BRIDGE else VIMEO_BRIDGE
    return """<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width, initial-scale=1"><style>html,body{margin:0;height:100%;background:${ViewerGround.css()}}iframe{display:block;border:0;width:100vw;height:56.25vw}</style></head>""" +
        """<body><iframe id="f" src="${player.escaped()}" allow="autoplay; encrypted-media" referrerpolicy="strict-origin-when-cross-origin"></iframe>""" +
        """<script>var f=document.getElementById('f'),len=0,at=0,q=[];function send(o){f.contentWindow.postMessage(JSON.stringify(o),'*');}""" +
        """$bridge;rd.news=function(){return {len:len,at:at,events:q.splice(0)};};</script></body></html>"""
}

@Suppress("ktlint:standard:max-line-length") // Script, kept as the browser reads it.
private const val YOUTUBE_BRIDGE = """
function tell(c,a){send({event:'command',func:c,args:a||[],id:1,channel:'widget'});}
var heard=false;
function hello(){if(heard)return;send({event:'listening',id:1,channel:'widget'});tell('addEventListener',['onError']);setTimeout(hello,250);}
f.addEventListener('load',hello);
window.addEventListener('message',function(e){if(e.source!==f.contentWindow)return;heard=true;var d;try{d=JSON.parse(e.data);}catch(x){return;}
if(d.event==='onReady')q.push('ready');
if(d.event==='infoDelivery'&&d.info){var i=d.info;if(i.duration)len=i.duration;if(i.currentTime!=null)at=i.currentTime;if(i.playerState===0)q.push('ended');}
if(d.event==='onError')q.push(d.info===101||d.info===150?'refused':'lost');});
window.rd={play:function(){tell('playVideo');},pause:function(){tell('pauseVideo');},seek:function(ms){tell('seekTo',[ms/1000,true]);}};
"""

@Suppress("ktlint:standard:max-line-length") // Script, kept as the browser reads it.
private const val VIMEO_BRIDGE = """
function tell(m,v){send(v===undefined?{method:m}:{method:m,value:v});}
window.addEventListener('message',function(e){if(e.source!==f.contentWindow)return;var d;try{d=JSON.parse(e.data);}catch(x){return;}
if(d.event==='ready'){['timeupdate','ended','error'].forEach(function(k){tell('addEventListener',k);});q.push('ready');}
if(d.event==='timeupdate'&&d.data){at=d.data.seconds;len=d.data.duration;}
if(d.event==='ended')q.push('ended');
if(d.event==='error')q.push('lost');});
window.rd={play:function(){tell('play');},pause:function(){tell('pause');},seek:function(ms){tell('setCurrentTime',ms/1000);}};
"""

private fun String.escaped() = replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")
