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
        ?: return null
    val containment = ObjectClass.entries.find { it.name.equals(containWord, true) }
    return Acs(
        containment = containment ?: ObjectClass.ESOTERIC,
        clearanceLevel = names.firstNotNullOfOrNull { Clearance.matchEntire(it)?.groupValues?.get(1)?.toInt() },
        secondaryClass = written("second-class")?.capitalized(),
        disruption = (written("disrupt-class") ?: names.firstOrNull { n -> DisruptionClass.entries.any { it.name.equals(n, true) } })
            ?.let { word -> DisruptionClass.entries.find { it.name.equals(word, true) } },
        risk = (written("risk-class") ?: names.firstOrNull { n -> RiskClass.entries.any { it.name.equals(n, true) } })
            ?.let { word -> RiskClass.entries.find { it.name.equals(word, true) } },
        containmentName = if (containment == null) containWord.capitalized() else null,
    )
}

/** An older class header (`div.scale`): the object class, and the level the page is cleared for. */
internal fun classScale(scale: Element): Acs? {
    val word = scale.selectFirst(".obj")?.classNames()?.firstOrNull { it != "obj" } ?: return null
    val known = ObjectClass.entries.find { it.name.equals(word, true) }
    val level = scale.selectFirst(".level-text")?.text()?.let { Regex("""(\d+)\s*/""").find(it)?.groupValues?.get(1)?.toIntOrNull() }
    return Acs(known ?: ObjectClass.ESOTERIC, level, containmentName = if (known == null) word.capitalized() else null)
}

/** Authors leave fields of the bar's template unfilled, or write that there is none. */
private fun String.isGiven() = isNotEmpty() && !startsWith("{$") && lowercase() !in setOf("none", "n/a", "na", "-", "—")

private fun String.capitalized() = lowercase().replaceFirstChar { it.uppercase() }
