package app.redacted.reader.original

import java.net.URI
import java.net.URLDecoder

/** A footnote tapped in a page in the web view: its [number] and its [note], as the page writes it. */
internal data class PageNote(val number: Int, val note: String)

/**
 * Rewires the wiki's footnote numbers: instead of scrolling to the note (which Fragment hides), each leads to an
 * address of the app's own carrying the note's text, so the app can show its footnote card. The page gets no way into
 * the app: the address is only a link, read when tapped.
 */
internal const val NOTE_LINKS =
    "(function(){[].forEach.call(document.querySelectorAll('a.footnoteref'),function(a){" +
        "var n=(a.id||'').replace('footnoteref-',''),f=document.getElementById('footnote-'+n);if(!n||!f)return;" +
        "var t=(f.innerText||f.textContent).replace(/^\\s*\\d+\\.\\s*/,'');" +
        "a.removeAttribute('onclick');a.href='redacted://footnote/'+n+'?t='+encodeURIComponent(t)})})()"

/** The footnote an address from [NOTE_LINKS] stands for; null for any other address. */
internal fun pageNote(url: String): PageNote? {
    val address = runCatching { URI(url) }.getOrNull() ?: return null
    if (address.scheme != "redacted" || address.host != "footnote") return null
    val number = address.path.removePrefix("/").toIntOrNull() ?: return null
    val text = address.rawQuery?.split('&')?.firstOrNull { it.startsWith("t=") }?.removePrefix("t=").orEmpty()
    // The page's encodeURIComponent leaves a plus sign as it is; URLDecoder would read it as a space.
    return PageNote(number, URLDecoder.decode(text.replace("+", "%2B"), "UTF-8"))
}
