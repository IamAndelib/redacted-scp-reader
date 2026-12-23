package app.redacted.reader.parser

import app.redacted.reader.model.Acs
import app.redacted.reader.model.DisruptionClass
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.RiskClass
import org.jsoup.nodes.Element

private val Clearance = Regex("""clear-(\d)""")

/**
 * The Anomaly Classification System bar ([bar] is its `div.anom-bar-container`). The words in it win over the names on
 * the container. Null when it names no containment class.
 */
internal fun classBar(bar: Element): Acs? {
    fun written(part: String) = bar.selectFirst(".$part .class-text")?.text()?.trim()?.takeIf { it.isGiven() }
    val names = bar.classNames()
    val containWord = written("contain-class") ?: names.firstOrNull { name -> ObjectClass.entries.any { it.name.equals(name, true) } }
        // A page that writes "none" or "null" says so on purpose; only a field of the template left as it was says nothing.
        ?: bar.selectFirst(".contain-class .class-text")?.text()?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith("{$") }
        ?: return null
    val containment = objectClass(containWord)
    val disruptWord = written("disrupt-class") ?: names.firstOrNull { n -> DisruptionClass.entries.any { it.name.equals(n, true) } }
    val riskWord = written("risk-class") ?: names.firstOrNull { n -> RiskClass.entries.any { it.name.equals(n, true) } }
    return Acs(
        containment = containment ?: ObjectClass.ESOTERIC,
        clearanceLevel = names.firstNotNullOfOrNull { Clearance.matchEntire(it)?.groupValues?.get(1)?.toInt() },
        secondaryClass = written("second-class")?.capitalized(),
        disruption = disruptWord?.let { word -> DisruptionClass.entries.find { it.name.equals(word, true) } },
        risk = riskWord?.let { word -> RiskClass.entries.find { it.name.equals(word, true) } },
        containmentName = if (containment == null) containWord.capitalized() else null,
        // A scale the page made up keeps its word, so it isn't lost.
        disruptionName = disruptWord?.takeIf { word -> DisruptionClass.entries.none { it.name.equals(word, true) } }?.capitalized(),
        riskName = riskWord?.takeIf { word -> RiskClass.entries.none { it.name.equals(word, true) } }?.capitalized(),
    )
}

/** An older class header (`div.scale`): the object class, and the level the page is cleared for. */
internal fun classScale(scale: Element): Acs? {
    val word = scale.selectFirst(".obj")?.classNames()?.firstOrNull { it != "obj" } ?: return null
    val known = objectClass(word)
    val level = scale.selectFirst(".level-text")?.text()?.let { Regex("""(\d+)\s*/""").find(it)?.groupValues?.get(1)?.toIntOrNull() }
    return Acs(known ?: ObjectClass.ESOTERIC, level, containmentName = if (known == null) word.capitalized() else null)
}

/** One of the known classes, also in British spelling. */
private fun objectClass(word: String): ObjectClass? =
    word.replace("ised", "ized", ignoreCase = true).let { w -> ObjectClass.entries.find { it.name.equals(w, true) } }

/** Authors leave fields of the bar's template unfilled, or write that there is none. */
private fun String.isGiven() = isNotEmpty() && !startsWith("{$") && lowercase() !in setOf("none", "null", "n/a", "na", "-", "—")

private fun String.capitalized() = lowercase().replaceFirstChar { it.uppercase() }
