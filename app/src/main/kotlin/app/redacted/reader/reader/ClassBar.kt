package app.redacted.reader.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.OnClassColor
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

/** Disruption or risk as the panel shows it. [step] is null for a scale the page made up. */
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
    return listOfNotNull(
        line(R.string.disruption, acs.disruption?.title, acs.disruption?.let { it.ordinal + 1 }, acs.disruptionName),
        line(R.string.risk, acs.risk?.title, acs.risk?.let { it.ordinal + 1 }, acs.riskName),
    )
}

/** The class bar of the page, in one piece: the class on top, disruption and risk under it. One button, which explains them. */
@Composable
internal fun ClassPanel(acs: Acs, onExplain: () -> Unit, modifier: Modifier = Modifier) {
    val said = said(acs)
    val explain = stringResource(R.string.threat_assessment)
    val scales = scaleLines(acs)
    Column(
        modifier.fillMaxWidth().clip(PanelShape).background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(role = Role.Button, onClickLabel = explain, onClick = onExplain)
            .clearAndSetSemantics { contentDescription = "$said. $explain" },
    ) {
        Row(
            Modifier.fillMaxWidth().background(acs.containment.fill).padding(PanelPadding),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            Icon(painterResource(acs.containment.symbol), null, Modifier.size(26.dp), OnClassColor)
            Named(stringResource(R.string.class_label), className(acs.label), OnClassColor, Modifier.weight(1f))
            Glyph(Glyphs.NEXT, null, size = 18.dp, color = OnClassColor)
        }
        if (scales.isNotEmpty()) Scales(scales)
    }
}

/** Beside each other with a line between, or one under the other where a word would have to break. */
@Composable
private fun Scales(scales: List<ScaleLine>) = BoxWithConstraints {
    val measurer = rememberTextMeasurer()
    val widest = scales.maxOf { scale ->
        listOf(scale.name.uppercase() to LabelStyle, scale.value to ValueStyle).maxOf { (text, style) ->
            text.split(' ').maxOf { measurer.measure(it, style, softWrap = false).size.width }
        }
    }
    val needs = with(LocalDensity.current) { widest.toDp() } + PanelPadding * 2
    if (needs <= maxWidth / scales.size) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            scales.forEachIndexed { index, scale ->
                if (index > 0) VerticalDivider()
                Scale(scale, Modifier.weight(1f))
            }
        }
    } else {
        Column {
            scales.forEachIndexed { index, scale ->
                if (index > 0) HorizontalDivider()
                Scale(scale, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Scale(scale: ScaleLine, modifier: Modifier) = Column(modifier.padding(PanelPadding), Arrangement.spacedBy(6.dp)) {
    Named(scale.name.uppercase(), scale.value, MaterialTheme.colorScheme.onSurface)
    // A scale of the page's own has no steps to fill.
    if (scale.step != null) Meter(scale.step, MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun Named(name: String, value: String, color: Color, modifier: Modifier = Modifier) = Column(modifier) {
    Text(name, color = color.copy(alpha = 0.8f), style = LabelStyle)
    Text(value, color = color, style = ValueStyle)
}

/**
 * Five squares, the first [step] filled in the heat of their own steps, as on the threat card's ladders; the rest only
 * outlined in [ink]. Never the only clue: the name of the step is always written next to it.
 */
@Composable
internal fun Meter(step: Int, ink: Color, modifier: Modifier = Modifier, square: Dp = 10.dp) {
    Row(modifier, Arrangement.spacedBy(2.dp)) {
        repeat(5) { at ->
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
        scaleLines(acs).map { it.said }

    ).joinToString(". ")

private val PanelShape = RoundedCornerShape(8.dp)
private val PanelPadding = 14.dp
private val LabelStyle = TextStyle(fontFamily = FactFont, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.8.sp)
private val ValueStyle = TextStyle(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)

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
