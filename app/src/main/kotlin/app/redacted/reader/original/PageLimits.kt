package app.redacted.reader.original

import android.annotation.SuppressLint
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import java.io.ByteArrayInputStream

/** What a page may do here: run its own scripts and nothing more. */
@SuppressLint("SetJavaScriptEnabled")
internal fun WebView.lockDown() = settings.run {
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
 * Gives back the focus a touch gave it, and takes no new one: to be called before Compose takes the view off the page.
 * Compose would hand the focus back itself, but in the middle of taking the view away: the page is laid out with the view
 * half gone, and the next layout crashes the app.
 */
internal fun WebView.giveUpFocus() {
    // Not to be found again either: without a touch screen, the phone looks for the next place to give the focus to.
    isFocusable = false
    clearFocus()
}

/** The answer for a server that a page may not ask. */
internal fun refused() =
    WebResourceResponse("text/plain", "utf-8", 403, "Not from the wiki", emptyMap(), ByteArrayInputStream(ByteArray(0)))
