package app.redacted.reader.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.OnClassColor
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.designsystem.fill
import app.redacted.reader.designsystem.heat
import app.redacted.reader.designsystem.symbol
import app.redacted.reader.model.Acs
import app.redacted.reader.model.DisruptionClass
import app.redacted.reader.model.RiskClass

/** The class bar, and the card that explains it when it is tapped. */
@Composable
internal fun ClassBarView(acs: Acs, modifier: Modifier = Modifier) {
    var explained by rememberSaveable { mutableStateOf(false) }
    ClassPanel(acs, { explained = true }, modifier)
    if (explained) ThreatCard(acs) { explained = false }
}

/** How many steps every scale has. */
private const val STEPS = 5

/** Disruption, risk or the level as the panel shows it. [step] is null for a scale the page made up. */
private class ScaleLine(val name: String, val said: String, val value: String, val step: Int?)

@Composable
private fun scaleLines(acs: Acs): List<ScaleLine> {
    @Composable
    fun line(kind: Int, known: Int?, step: Int?, written: String?): ScaleLine? {
        val value = known?.let { stringResource(it) } ?: written ?: return null
        val name = stringResource(kind)
        val said =
            if (step != null) stringResource(R.string.level_of, name, value, step) else stringResource(R.string.scale_named, name, value)
        return ScaleLine(name, said, value, step)
    }
    val threats = listOfNotNull(
        line(R.string.disruption, acs.disruption?.title, acs.disruption?.let { it.ordinal + 1 }, acs.disruptionName),
        line(R.string.risk, acs.risk?.title, acs.risk?.let { it.ordinal + 1 }, acs.riskName),
    )
    // Older headers have neither: they say who may read the file.
    return threats.ifEmpty { clearanceLines(acs) }
}

@Composable
private fun clearanceLines(acs: Acs): List<ScaleLine> {
    val clearance = stringResource(R.string.clearance)
    val level = acs.clearanceLevel?.let { stringResource(R.string.clearance_level, it) }
    return listOfNotNull(
        level?.let { ScaleLine(clearance, "$clearance: $it", it, acs.clearanceLevel?.takeIf { step -> step in 1..STEPS }) },
        acs.access?.let { stringResource(R.string.access).let { name -> ScaleLine(name, "$name: $it", it, null) } },
    )
}

/** The class bar of the page, in one piece: the class on top, disruption and risk under it. One button, which explains them. */
@Composable
internal fun ClassPanel(acs: Acs, onExplain: () -> Unit, modifier: Modifier = Modifier) {
    val said = said(acs)
    val explain = stringResource(R.string.threat_assessment)
    val scales = scaleLines(acs)
    Column(
        modifier.fillMaxWidth().clip(PanelShape).background(cardGround())
            .clickable(role = Role.Button, onClickLabel = explain, onClick = onExplain)
            .clearAndSetSemantics { contentDescription = "$said. $explain" },
    ) {
        Row(
            Modifier.fillMaxWidth().background(acs.containment.fill).padding(PanelPadding),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            Icon(painterResource(acs.containment.symbol), null, Modifier.size(26.dp), OnClassColor)
            Named(stringResource(R.string.class_label), className(acs.label), OnClassColor, Modifier.weight(1f), acs.formerly)
            Glyph(Glyphs.NEXT, null, size = 18.dp, color = OnClassColor)
        }
        if (scales.isNotEmpty()) Scales(scales)
    }
}

/** Beside each other with a line between, or one under the other where a word would have to break. */
@Composable
private fun Scales(scales: List<ScaleLine>) = Layout({
    scales.forEach { Scale(it, Modifier.fillMaxWidth()) }
    repeat(scales.size - 1) { Box(Modifier.background(DividerDefaults.color)) }
}, measurePolicy = ScalesPolicy(scales.size))

/** Lays out [count] scales and the lines between them, which come after them. */
private class ScalesPolicy(private val count: Int) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val scales = measurables.take(count)
        val line = DividerDefaults.Thickness.roundToPx()
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else beside(scales, line)
        val longestWord = scales.maxOf { it.minIntrinsicWidth(Constraints.Infinity) }
        return if (longestWord * count <= width) beside(measurables, width, line) else under(measurables, width, line)
    }

    private fun beside(scales: List<IntrinsicMeasurable>, line: Int) =
        scales.maxOf { it.maxIntrinsicWidth(Constraints.Infinity) } * count + line * (count - 1)

    private fun MeasureScope.beside(measurables: List<Measurable>, width: Int, line: Int): MeasureResult {
        val each = (width - line * (count - 1)) / count
        val scales = measurables.take(count).map { it.measure(Constraints.fixedWidth(each)) }
        val height = scales.maxOf { it.height }
        val lines = measurables.drop(count).map { it.measure(Constraints.fixed(line, height)) }
        return layout(width, height) {
            scales.forEachIndexed { i, scale -> scale.placeRelative(i * (each + line), 0) }
            lines.forEachIndexed { i, between -> between.placeRelative(i * (each + line) + each, 0) }
        }
    }

    private fun MeasureScope.under(measurables: List<Measurable>, width: Int, line: Int): MeasureResult {
        val scales = measurables.take(count).map { it.measure(Constraints.fixedWidth(width)) }
        val lines = measurables.drop(count).map { it.measure(Constraints.fixed(width, line)) }
        return layout(width, scales.sumOf { it.height } + line * (count - 1)) {
            var top = 0
            scales.forEachIndexed { i, scale ->
                scale.placeRelative(0, top)
                top += scale.height
                lines.getOrNull(i)?.placeRelative(0, top)
                top += line
            }
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) =
        measurables.take(count).maxOf { it.minIntrinsicWidth(height) }
}

@Composable
private fun Scale(scale: ScaleLine, modifier: Modifier) = Column(modifier.padding(PanelPadding), Arrangement.spacedBy(6.dp)) {
    Named(scale.name.uppercase(), scale.value, MaterialTheme.colorScheme.onSurface)
    // A scale of the page's own has no steps to fill.
    if (scale.step != null) Meter(scale.step, MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun Named(name: String, value: String, color: Color, modifier: Modifier = Modifier, formerly: List<String> = emptyList()) =
    Column(modifier) {
        Text(name, color = color.copy(alpha = 0.8f), style = LabelStyle)
        val words = buildAnnotatedString {
            formerly.forEach {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(it) }
                append(' ')
            }
            append(value)
        }
        Text(words, color = color, style = ValueStyle)
    }

/**
 * Five squares, the first [step] filled in the heat of their own steps, as on the threat card's ladders; the rest only
 * outlined in [ink]. Never the only clue: the name of the step is always written next to it.
 */
@Composable
internal fun Meter(step: Int, ink: Color, modifier: Modifier = Modifier, square: Dp = 10.dp) {
    Row(modifier, Arrangement.spacedBy(2.dp)) {
        repeat(STEPS) { at ->
            val shape = Modifier.size(square)
            Box(
                if (at <
                    step
                ) {
                    shape.background(heat(at + 1)).border(1.dp, ink.copy(alpha = 0.35f))
                } else {
                    shape.border(1.dp, ink.copy(alpha = 0.35f))
                },
            )
        }
    }
}

/** What a screen reader says for the panel. */
@Composable
private fun said(acs: Acs) = (
    listOf("${stringResource(R.string.class_label).lowercase().replaceFirstChar { it.uppercase() }}: ${className(acs.label)}") +
        listOfNotNull(acs.formerly.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.formerly, it.joinToString()) }) +
        scaleLines(acs).map { it.said }

    ).joinToString(". ")

private val PanelShape = Rounding.Card
private val PanelPadding = 14.dp
private val LabelStyle = TextStyle(fontFamily = FactFont, fontSize = TextSize.FINE, lineHeight = 15.sp, letterSpacing = 0.8.sp)
private val ValueStyle = TextStyle(fontSize = TextSize.NAME, lineHeight = 20.sp, fontWeight = FontWeight.Bold)

@get:StringRes
internal val DisruptionClass.title: Int
    get() = when (this) {
        DisruptionClass.DARK -> R.string.disruption_dark
        DisruptionClass.VLAM -> R.string.disruption_vlam
        DisruptionClass.KENEQ -> R.string.disruption_keneq
        DisruptionClass.EKHI -> R.string.disruption_ekhi
        DisruptionClass.AMIDA -> R.string.disruption_amida
    }

@get:StringRes
internal val RiskClass.title: Int
    get() = when (this) {
        RiskClass.NOTICE -> R.string.risk_notice
        RiskClass.CAUTION -> R.string.risk_caution
        RiskClass.WARNING -> R.string.risk_warning
        RiskClass.DANGER -> R.string.risk_danger
        RiskClass.CRITICAL -> R.string.risk_critical
    }
