package app.redacted.reader.original

import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/** The players' own frames: only these get the style sheet. */
internal val QUIET_ORIGINS = setOf("https://www.youtube-nocookie.com", "https://player.vimeo.com")

/**
 * Everything in a player but the video is hidden: titles, channel pictures, logos, buttons, end screens. By what it keeps
 * rather than by the parts' names, which the players change. An ad shows whole, so its own Skip stays reachable.
 */
internal const val QUIET_CSS =
    "*{visibility:hidden!important} video{visibility:visible!important} " +
        ".ad-showing,.ad-showing *{visibility:visible!important}"

/** Run at the document's start, before the player draws anything: then only the root element exists. */
internal const val QUIET_PLAYER =
    "(function(){var s=document.createElement('style');s.textContent='$QUIET_CSS';document.documentElement.appendChild(s)})()"

/** Gives [view] the style sheet for the players' frames, where the web view can; whether it could. */
internal fun quietPlayers(view: WebView): Boolean {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return false
    WebViewCompat.addDocumentStartJavaScript(view, QUIET_PLAYER, QUIET_ORIGINS)
    return true
}
