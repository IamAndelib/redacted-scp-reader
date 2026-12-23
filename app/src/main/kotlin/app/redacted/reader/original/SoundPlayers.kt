package app.redacted.reader.original

import app.redacted.reader.model.Block
import app.redacted.reader.model.siteOf

/**
 * A script that puts a plain player where the original has a sound in a frame, for the [sounds] the reader found: many of
 * those frames are drawn by a script from outside the wiki, which never loads here, so they stayed empty. Only sounds on
 * the wiki's own servers; no other could play here either.
 */
internal fun playersScript(sounds: List<Block.Sound>): String {
    val known = sounds.filter { isWikiServer(siteOf(it.url)) }.joinToString(",") { "${quoted(it.frame)}:${quoted(it.url)}" }
    if (known.isEmpty()) return ""
    return "(function(){var known={$known};function go(){[].forEach.call(document.querySelectorAll('iframe'),function(f){" +
        "var sound=known[f.getAttribute('src')];if(!sound)return;var a=document.createElement('audio');" +
        "a.controls=true;a.preload='none';a.src=sound;a.style.cssText='display:block;width:100%';f.parentNode.replaceChild(a,f)})}" +
        "if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',go);else go()})();"
}
