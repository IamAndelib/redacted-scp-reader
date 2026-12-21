package app.redacted.reader.original

private val WikiServers = listOf("scpwiki.com", "wikidot.com", "wdfiles.com")

/** Wikidot's own scripts and styles: the wiki's page waits for them and never finishes without them. */
private const val WikidotFiles = "d3g0gp89917ko0.cloudfront.net"

/** Whether a server belongs to the wiki. On the wiki's pages nothing else may load: no ads, no trackers. */
fun isWikiServer(host: String?): Boolean {
    val name = host?.lowercase()?.trimEnd('.') ?: return false
    return name == WikidotFiles || WikiServers.any { name == it || name.endsWith(".$it") }
}

/**
 * A script for the original page: it finds the part that starts with [hint] (its words, or its picture's file name),
 * scrolls it into the middle and outlines it in [color] under [label].
 */
fun findPartScript(hint: String, label: String, color: String): String = """
(function (hint, label, color) {
  var root = document.querySelector('#page-content') || document.body;
  var words = function (e) { return (e.textContent || '').replace(/\s+/g, ' ').trim(); };
  var found = null;
  var all = root.querySelectorAll('*');
  for (var i = 0; i < all.length; i++) {
    var e = all[i];
    var picture = e.tagName === 'IMG' && (e.getAttribute('src') || '').split('?')[0].split('/').pop() === hint;
    if (picture) { found = e.parentElement || e; break; }
    if (words(e).indexOf(hint) === 0 && (found === null || found.contains(e))) found = e;
  }
  if (found === null) return false;
  var tag = document.createElement('div');
  tag.textContent = label;
  tag.style.cssText = 'display:inline-block;background:' + color + ';color:#17191C;font:700 11px monospace;padding:2px 8px;border-radius:4px 4px 0 0;margin-top:16px';
  found.parentNode.insertBefore(tag, found);
  found.style.outline = '3px solid ' + color;
  found.style.outlineOffset = '4px';
  found.scrollIntoView({ block: 'center' });
  return true;
})(${quoted(hint)}, ${quoted(label)}, ${quoted(color)});
""".trimIndent()

/** [text] as a string of the script, safe inside a page whatever it holds. */
private fun quoted(text: String): String = buildString {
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
