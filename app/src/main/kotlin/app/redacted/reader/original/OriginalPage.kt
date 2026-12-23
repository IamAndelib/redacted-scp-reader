package app.redacted.reader.original

import app.redacted.reader.designsystem.HazardBlack
import app.redacted.reader.designsystem.ReadingRoomPaper
import app.redacted.reader.designsystem.css
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.linkTarget
private val WikiServers = listOf("scpwiki.com", "wikidot.com", "wdfiles.com", "scp-wiki.net")

/** Wikidot's own scripts and styles: the wiki's page waits for them and never finishes without them. */
private const val WIKIDOT_FILES = "d3g0gp89917ko0.cloudfront.net"

/** Whether a server belongs to the wiki. On the wiki's pages nothing else may load: no ads, no trackers. */
fun isWikiServer(host: String?): Boolean {
    val name = host?.lowercase()?.trimEnd('.') ?: return false
    return name == WIKIDOT_FILES || WikiServers.any { name == it || name.endsWith(".$it") }
}

/**
 * What the script for the original page is given: the part's start [hint] (its words, its picture's file name, or its frame's address), the
 * [label] and [color] that mark it, whether it is shown [alone] (Fragment) or in the whole page (Source), and the [ground]
 * of the room it is shown alone in.
 */
fun partArguments(hint: String, label: String, color: String, alone: Boolean, ground: String): String =
    listOf(quoted(hint), quoted(label), quoted(color), alone.toString(), quoted(ground)).joinToString(", ")

/**
 * A script for the original page: it undoes what it did last time, finds the part, opens the wiki's folds and tabs
 * around it, and either marks it in the whole page and brings it to the middle, or hides everything else so it stands
 * alone on a dark ground. Every change keeps what it replaced, so the next call can undo it: switching needs no new page.
 * Returns whether the part was found.
 */
fun partScript(hint: String, label: String, color: String, alone: Boolean, ground: String): String =
    "($PartFunction)(${partArguments(hint, label, color, alone, ground)});"

@Suppress("ktlint:standard:max-line-length") // Script, kept as the browser reads it.
private val PartFunction = """
function (hint, label, color, alone, ground) {
  var kept = document.querySelectorAll('[data-rd-kept]');
  for (var k = 0; k < kept.length; k++) {
    kept[k].setAttribute('style', kept[k].getAttribute('data-rd-kept'));
    kept[k].removeAttribute('data-rd-kept');
  }
  var tags = document.querySelectorAll('[data-rd-tag]');
  for (var t = 0; t < tags.length; t++) tags[t].remove();
  var keep = function (e) { if (!e.hasAttribute('data-rd-kept')) e.setAttribute('data-rd-kept', e.getAttribute('style') || ''); };
  // Before the page's own styles: some themes insist on showing their footer or title.
  var show = function (e, how) { keep(e); e.style.setProperty('display', how, 'important'); };
  var root = document.querySelector('#page-content') || document.body;
  var words = function (e) { return (e.textContent || '').replace(/\s+/g, ' ').trim(); };
  var found = null;
  var all = root.querySelectorAll('*');
  for (var i = 0; i < all.length; i++) {
    var e = all[i];
    var picture = e.tagName === 'IMG' && (e.getAttribute('src') || '').split('?')[0].split('/').pop() === hint;
    if (picture) { found = e.parentElement || e; break; }
    if (e.tagName === 'IFRAME' && e.getAttribute('src') === hint) { found = e; break; }
    if (words(e).indexOf(hint) === 0 && (found === null || found.contains(e))) found = e;
  }
  if (found === null) return false;
  for (var a = found; a && a !== document.body; a = a.parentElement) {
    if (a.classList.contains('collapsible-block')) {
      var folded = a.querySelector(':scope > .collapsible-block-folded');
      var unfolded = a.querySelector(':scope > .collapsible-block-unfolded');
      if (folded) show(folded, 'none');
      if (unfolded) show(unfolded, 'block');
    }
    if (a.parentElement && a.parentElement.classList.contains('yui-content')) show(a, 'block');
  }
  keep(found);
  found.style.outline = '3px solid ' + color;
  found.style.outlineOffset = '4px';
  if (alone) {
    for (var p = found; p !== document.body; p = p.parentElement) {
      var parent = p.parentElement;
      for (var c = 0; c < parent.children.length; c++) {
        var other = parent.children[c];
        if (other !== p && ['SCRIPT', 'STYLE', 'LINK'].indexOf(other.tagName) < 0) show(other, 'none');
      }
      if (parent !== document.body) {
        keep(parent);
        parent.style.cssText += ';margin:0;padding:0;border:0;height:auto;min-height:0;float:none;width:auto;min-width:0;max-width:none;background:transparent;box-shadow:none';
      }
    }
    [document.documentElement, document.body].forEach(function (e) { keep(e); e.style.background = ground; e.style.margin = '0'; });
    // In the middle, within reach of a thumb; one taller than the screen begins at the top.
    document.body.style.cssText += ';padding:24px 16px;box-sizing:border-box;min-height:100vh;display:flex;flex-direction:column';
    var top = found;
    while (top.parentElement !== document.body) top = top.parentElement;
    top.style.setProperty('margin', 'auto 0', 'important');
    var bare = getComputedStyle(found).backgroundColor === 'rgba(0, 0, 0, 0)';
    found.style.cssText += ';padding:12px;border-radius:8px' + (bare ? ';background:${ReadingRoomPaper.css()};color:${HazardBlack.css()}' : '');
    window.scrollTo(0, 0);
    found.scrollIntoView({ block: 'nearest' });
  } else {
    var tag = document.createElement('div');
    tag.setAttribute('data-rd-tag', '');
    tag.textContent = label;
    tag.style.cssText = 'display:inline-block;background:' + color + ';color:${HazardBlack.css()};font:700 11px monospace;padding:2px 8px;border-radius:4px 4px 0 0;margin-top:16px';
    // Above a row of things, not in it: there it would push the part aside, off the screen.
    var spot = found;
    while (spot.parentElement !== document.body && /flex|grid/.test(getComputedStyle(spot.parentElement).display)) spot = spot.parentElement;
    spot.parentNode.insertBefore(tag, spot);
    found.scrollIntoView({ block: 'center' });
  }
  return true;
}
""".trimIndent()

/** The file a link inside the original leads to, to open in the reader; null for the original's own page and anything else. */
fun fileToOpen(url: String, start: String): String? {
    val target = linkTarget(url) as? LinkTarget.File ?: return null
    return target.slug.takeIf { it != (linkTarget(start) as? LinkTarget.File)?.slug }
}

/** [text] as a string of the script, safe inside a page whatever it holds. */
internal fun quoted(text: String): String = buildString {
    append('"')
    for (c in text) {
        when {
            c == '"' -> append("\\\"")
            c == '\\' -> append("\\\\")
            c == '<' || c == '>' || c == '&' || c.code < 0x20 || c == '\u2028' || c == '\u2029' -> append("\\u%04x".format(c.code))
            else -> append(c)
        }
    }
    append('"')
}

/** [url] over https when it asks for plain http: the app loads nothing unencrypted, and the wiki answers both. */
internal fun encrypted(url: String): String = if (url.startsWith("http://", ignoreCase = true)) "https://" + url.substring(7) else url
