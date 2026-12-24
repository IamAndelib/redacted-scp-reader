package app.redacted.reader.original

import android.content.Context
import android.view.ViewGroup
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.redacted.reader.designsystem.ViewerGround
import app.redacted.reader.designsystem.css
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.sourceUrl
import kotlinx.coroutines.delay

/** How often the program's page is looked at. */
private const val LOOK_MS = 500L

/**
 * A program of the author's that runs: the same one on the page and over the whole screen, so that filling the screen
 * doesn't start it again. It gets nothing but the wiki's servers and leaves nothing on the phone.
 */
internal class LiveProgram(context: Context, frame: String, onLink: (LinkTarget) -> Unit, onLost: () -> Unit) {
    /** Whether its page has loaded. */
    var there by mutableStateOf(false)
        private set

    /** What it shows by now. */
    var look by mutableStateOf<LiveLook?>(null)
        private set

    /** How wide it was made, when that is narrower than its frame: it is drawn larger then, to fill it. */
    var fit by mutableStateOf<Int?>(null)
        private set

    /** How wide the place is that it is shown in now, in the screen's pixels. */
    private var room = 0

    val view = WebView(context).apply {
        lockDown()
        // Some keep how far the reader got; it goes again with the program.
        settings.domStorageEnabled = true
        webViewClient = LiveGuard(onLink, onThere = { there = true }, onLost = {
            leave()
            onLost()
        })
        webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) = request.deny()
        }
        keepsItsMoves()
        loadUrl(sourceUrl(frame.removePrefix("/")))
    }

    suspend fun watch() {
        val dark = darkUnder(ViewerGround.css())
        while (true) {
            view.evaluateJavascript(dark, null)
            LiveLook.of(view.ask(LOOK))?.let {
                look = it
                if (fit == null) it.fit?.let(::fill)
            }
            delay(LOOK_MS)
        }
    }

    /** Draws the program, made [wide] pixels wide, as large as its frame. */
    @VisibleForTesting
    internal fun fill(wide: Int) {
        fit = wide
        view.settings.useWideViewPort = true
        view.settings.loadWithOverviewMode = true
        scale()
    }

    /** Tells it that it is shown [wide] screen pixels wide now: by itself a web view keeps the scale of the whole screen when it is back on the page. */
    fun shownAt(wide: Int) {
        room = wide
        scale()
    }

    private fun scale() {
        val wide = fit ?: return
        if (room > 0) view.evaluateJavascript(widthOf(wide, room / view.resources.displayMetrics.density / wide), null)
    }

    /** Takes it out of its place, to be called before the page is told that it goes. In its next place it can be touched again. */
    fun leave() {
        view.giveUpFocus()
        (view.parent as? ViewGroup)?.removeView(view)
        view.isFocusableInTouchMode = true
    }

    fun close() {
        view.destroy()
        WebStorage.getInstance().deleteAllData()
        forgetCookies()
    }
}

/** The program in the frame with the address [frame], until it leaves the page. Links go to [onLink] like every other link of the file. */
@Composable
internal fun rememberLiveProgram(frame: String, onLink: (LinkTarget) -> Unit, onLost: () -> Unit): LiveProgram {
    val context = LocalContext.current
    val follow by rememberUpdatedState(onLink)
    val lose by rememberUpdatedState(onLost)
    val program = remember(frame) { LiveProgram(context, frame, { follow(it) }, { lose() }) }
    DisposableEffect(program) { onDispose(program::close) }
    LaunchedEffect(program, program.there) { if (program.there) program.watch() }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { program.view.onPause() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { program.view.onResume() }
    return program
}
