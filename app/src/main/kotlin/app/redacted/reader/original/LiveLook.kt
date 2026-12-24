package app.redacted.reader.original

/**
 * What a running program shows, in its page's own pixels: the page is [wide] and [high], and what it draws reaches from
 * [left] to [right]. [largest] is the width of the largest thing it draws (a picture, a canvas, a colored box).
 */
internal data class LiveLook(val wide: Int, val left: Int, val right: Int, val largest: Int, val high: Int) {
    /**
     * How wide the page should be for the drawing to fill it, when that is narrower than its frame; else null. Only for
     * something large of a set width: a few words or a button at the left are not blown up.
     */
    val fit: Int? get() = (left + right).takeIf { largest >= LARGE && it < wide * NEARLY }

    companion object {
        /** From what [LOOK] answers, "[371,8,308,300,241]"; null while there is no page yet. */
        fun of(answer: String): LiveLook? {
            val said = answer.trim('[', ']').split(',').map { it.trim().toIntOrNull() ?: return null }
            return if (said.size == SAID && said[0] > 0) LiveLook(said[0], said[1], said[2], said[3], said[4]) else null
        }
    }
}

private const val SAID = 5
private const val LARGE = 200
private const val NEARLY = 0.97f

/**
 * Asks the page for a [LiveLook]. As high as the page counts all of it when it is higher than its frame, else what is in it.
 */
internal val LOOK = """
    (function() {
      var root = document.documentElement, body = document.body;
      if (!body) return null;
      var left = innerWidth, right = 0, largest = 0;
      [].forEach.call(body.querySelectorAll('*'), function(it) {
        var style = getComputedStyle(it), box = it.getBoundingClientRect();
        if (!box.width || !box.height || style.visibility == 'hidden') return;
        var drawn = /^(img|canvas|video|svg)$/i.test(it.tagName) || style.backgroundImage != 'none' ||
          !/^(transparent|rgba\(.*, 0\))$/.test(style.backgroundColor) || parseFloat(style.borderTopWidth) > 0;
        var words = [].some.call(it.childNodes, function(node) { return node.nodeType == 3 && node.data.trim(); });
        if (drawn && !/^(input|button|a|span)$/i.test(it.tagName)) largest = Math.max(largest, box.width);
        if (drawn || words) { left = Math.min(left, Math.max(0, box.left)); right = Math.max(right, box.right); }
      });
      var margins = getComputedStyle(body);
      var high = root.scrollHeight > innerHeight ? root.scrollHeight
        : body.offsetHeight + parseFloat(margins.marginTop) + parseFloat(margins.marginBottom);
      return [innerWidth, left, right, largest, high].map(Math.ceil);
    })()
""".trimIndent()

/** Lays the page out [wide] pixels wide and draws it [scale] times as large, no matter how it was drawn before. */
internal fun widthOf(wide: Int, scale: Float) = """
    (function() {
      var id = 'redacted-width', meta = document.getElementById(id) || document.createElement('meta');
      meta.id = id;
      meta.name = 'viewport';
      meta.content = 'width=$wide, initial-scale=$scale, minimum-scale=$scale, maximum-scale=$scale';
      document.head.appendChild(meta);
    })()
""".trimIndent()

/**
 * Decides once, as soon as there are words: puts [ground] under a page that has none of its own and light words: on the wiki it stands on a dark page, here it would
 * be white on white.
 */
internal fun darkUnder(ground: String) = """
    (function() {
      var root = document.documentElement, body = document.body;
      if (!body || root.dataset.redactedGround) return;
      var clear = function(it) {
        var style = getComputedStyle(it);
        return style.backgroundImage == 'none' && /^(transparent|rgba\(.*, 0\))$/.test(style.backgroundColor);
      };
      if (!clear(root) || !clear(body)) { root.dataset.redactedGround = 'own'; return; }
      var light = 0, dark = 0;
      [].forEach.call([body].concat([].slice.call(body.querySelectorAll('*'))), function(it) {
        var letters = [].reduce.call(it.childNodes, function(sum, node) {
          return sum + (node.nodeType == 3 ? node.data.trim().length : 0);
        }, 0);
        if (!letters || !it.getClientRects().length || getComputedStyle(it).visibility == 'hidden') return;
        for (var on = it; on && on != body; on = on.parentElement) if (!clear(on)) return;
        var rgb = getComputedStyle(it).color.match(/[\d.]+/g).map(Number);
        if (0.299 * rgb[0] + 0.587 * rgb[1] + 0.114 * rgb[2] > 160) light += letters; else dark += letters;
      });
      if (!light && !dark) return;
      root.dataset.redactedGround = light > dark ? 'dark' : 'white';
      if (light > dark) root.style.backgroundColor = '$ground';
    })()
""".trimIndent()
