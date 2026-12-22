package app.redacted.reader.parser.css

import org.jsoup.nodes.Element
import java.util.IdentityHashMap

/** How deep custom properties may refer to each other, and how long a value they may build: past it, a cycle or a bomb. */
private const val DEEPEST_VARIABLES = 8
private const val LONGEST_VALUE = 10_000

/** The value of each asked property on an element, as the cascade decides it. */
internal class Cascade(private val matched: Matched) {
    private val winners = IdentityHashMap<Element, HashMap<Pair<String?, Boolean>, Map<String, String>>>()

    /**
     * The winning value of [property] on [element] (or its [pseudo] part), `var()` replaced; `unset` when a custom
     * property it needs is missing, as in a browser; null when nothing sets it.
     */
    fun value(element: Element, property: String, pseudo: String? = null, engaged: Boolean = false): String? =
        winning(element, pseudo, engaged)[property]?.let { resolve(element, it, 0, engaged) ?: "unset" }

    private fun winning(element: Element, pseudo: String?, engaged: Boolean): Map<String, String> =
        winners.getOrPut(element) { HashMap() }.getOrPut(pseudo to engaged) {
            val best = HashMap<String, Applied>()
            for (applied in matched.byElement[element].orEmpty()) {
                val applies = applied.pseudo == pseudo && (if (engaged) applied.engaged else applied.atRest)
                if (applies && best[applied.property].let { it == null || applied.weight > it.weight }) best[applied.property] = applied
            }
            best.mapValues { it.value.value }
        }

    /** [value] with each `var(--name, fallback)` replaced; null when one can't be. */
    private fun resolve(element: Element, value: String, depth: Int, engaged: Boolean): String? {
        val out = StringBuilder()
        var from = 0
        var start = value.indexOf("var(", ignoreCase = true)
        var ok = depth <= DEEPEST_VARIABLES
        while (ok && start >= 0) {
            val end = value.closingEnd(start + "var".length)
            val inside = value.substring(start + "var(".length, (end - 1).coerceAtLeast(start + "var(".length))
            val name = inside.substringBefore(',').trim()
            val fallback = if (',' in inside) inside.substringAfter(',').trim() else null
            val found = custom(element, name, depth + 1, engaged) ?: fallback?.let { resolve(element, it, depth + 1, engaged) }
            out.append(value, from, start).append(found.orEmpty())
            ok = found != null && out.length <= LONGEST_VALUE
            from = end
            start = value.indexOf("var(", from, ignoreCase = true)
        }
        return if (ok) out.append(value, from, value.length).toString() else null
    }

    /** A custom property at rest or [engaged], set on the element or inherited from the nearest parent that sets it. */
    private fun custom(element: Element, name: String, depth: Int, engaged: Boolean): String? =
        generateSequence(element) { it.parent() }.firstNotNullOfOrNull { holder ->
            winning(holder, null, engaged)[name]?.let { holder to it }
        }?.let { (holder, raw) -> resolve(holder, raw, depth, engaged) }
}
