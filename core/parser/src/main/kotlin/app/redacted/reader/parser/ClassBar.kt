package app.redacted.reader.parser

import app.redacted.reader.model.Acs
import app.redacted.reader.model.DisruptionClass
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.RiskClass
import org.jsoup.nodes.Element

private val Clearance = Regex("""clear-(\d)""")
private val LevelOf = Regex("""(\d+)\s*/""")
private val ClassOf = Regex("""\s*Object Class:\s*(.*)""", RegexOption.IGNORE_CASE)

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

/** An older class header: a box, or in the oldest a table. Null for one that can't be read whole. */
internal fun olderHeader(header: Element): Acs? = if (header.normalName() == "table") classTable(header) else classScale(header)

/** An older class header (`div.scale`): the object class, and the level the page is cleared for. */
internal fun classScale(scale: Element): Acs? {
    val word = scale.selectFirst(".obj")?.classNames()?.firstOrNull { it != "obj" } ?: return null
    val known = objectClass(word)
    return Acs(
        known ?: ObjectClass.ESOTERIC,
        scale.selectFirst(".level-text")?.text()?.let(::level),
        containmentName = if (known == null) word.capitalized() else null,
        access = scale.selectFirst(".class1 .class-text")?.text()?.trim()?.takeIf { it.isGiven() }?.capitalized(),
    )
}

/** The level in words such as "2/0000 LEVEL 2/0000". */
private fun level(words: String): Int? = LevelOf.find(words)?.groupValues?.get(1)?.toIntOrNull()

/**
 * The oldest header (`table.scale`): level and access on the left, a badge that is an all but empty picture, number and class
 * on the right. Null when it says anything more: then the table stays as it is.
 */
internal fun classTable(table: Element): Acs? {
    val (level, access) = lines(table, "td.class1") ?: return null
    val (number, objectClass) = lines(table, "td.item1") ?: return null
    val struck = objectClass.select("*").filter { it.isStruck() && it.parents().none(Element::isStruck) }
    val now = objectClass.clone().apply { select("*").filter { it.isStruck() }.forEach { it.remove() } }.text()
    val word = ClassOf.matchEntire(now)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
    if (word == null || !number.text().startsWith("Item #") || table.select("img").size > 1) return null
    val known = objectClass(word)
    return Acs(
        known ?: ObjectClass.ESOTERIC,
        level(level.text()),
        // As written: "N/A" and "Thaumiel/Uncontained" have capitals of their own.
        containmentName = if (known == null) word else null,
        access = access.text().trim().takeIf { it.isGiven() }?.capitalized(),
        formerly = struck.map { it.text().trim() },
    )
}

/** The two lines of a [cell] of the oldest header; null when it has anything else in it. */
private fun lines(table: Element, cell: String): Pair<Element, Element>? =
    table.select(cell).singleOrNull()?.children()?.takeIf { it.size == 2 && it.all { line -> line.normalName() == "h1" } }?.let {
        it[0] to
            it[1]
    }

private fun Element.isStruck() = normalName() in setOf("s", "del", "strike") || style("text-decoration")?.contains("line-through") == true

/** One of the known classes, also in British spelling. */
private fun objectClass(word: String): ObjectClass? =
    word.replace("ised", "ized", ignoreCase = true).let { w -> ObjectClass.entries.find { it.name.equals(w, true) } }

/** Authors leave fields of the bar's template unfilled, or write that there is none. */
private fun String.isGiven() = isNotEmpty() && !startsWith("{$") && lowercase() !in setOf("none", "null", "n/a", "na", "-", "—")

private fun String.capitalized() = lowercase().replaceFirstChar { it.uppercase() }
