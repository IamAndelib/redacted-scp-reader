package app.redacted.reader.original

/**
 * Asks for each picture linked by plain http over https instead: the web view never upgrades them itself, and the app
 * refuses anything unencrypted, so they were left out (a dossier's pictures, say).
 */
internal const val SAFE_PICTURES =
    "[].forEach.call(document.querySelectorAll('img[src^=\"http:\"]'),function(i){i.src=i.src.replace(/^http:/,'https:')})"

/**
 * What the app changes in a page, run as it first shows and again once it has come in (each part may run twice): the
 * fit at once, so it never shows too wide; the pictures, footnote numbers, wide boxes and whatever else is too wide once
 * the page's text is all there.
 */
internal const val PAGE_TOUCHES =
    "$FIT_PAGE;$OUTSIDE_PAGE;(function(){function go(){$SAFE_PICTURES;$NOTE_LINKS;$CENTRE_BOXES;$KEEP_IN}" +
        "if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',go);else go()})()"
