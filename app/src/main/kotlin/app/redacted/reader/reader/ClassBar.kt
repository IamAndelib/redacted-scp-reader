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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.BookFont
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
import kotlinx.coroutines.launch

/** The tiles, and the card that explains them when they are tapped. */
@Composable
internal fun ClassBarView(acs: Acs, modifier: Modifier = Modifier) {
    var explained by rememberSaveable { mutableStateOf(false) }
    ClassTiles(acs, { explained = true }, modifier)
    if (explained) ThreatCard(acs) { explained = false }
}

/** Disruption or risk as the tiles show it. [step] is null for a scale the page made up. */
private class ScaleLine(val tile: String, val said: String, val value: String, val step: Int?)

@Composable
private fun scaleLines(acs: Acs): List<ScaleLine> {
    @Composable
    fun line(tile: Int, kind: Int, known: Int?, step: Int?, written: String?): ScaleLine? {
        val value = known?.let { stringResource(it) } ?: written ?: return null
        val name = stringResource(kind)
        return ScaleLine(
            stringResource(tile),
            if (step != null) stringResource(R.string.level_of, name, value, step) else stringResource(R.string.scale_named, name, value),
            value,
            step,
        )
    }
    return listOfNotNull(
        line(
            R.string.disruption_tile,
            R.string.disruption,
            acs.disruption?.title,
            acs.disruption?.let {
                it.ordinal + 1
            },
            acs.disruptionName,
        ),
        line(R.string.risk_tile, R.string.risk, acs.risk?.title, acs.risk?.let { it.ordinal + 1 }, acs.riskName),
    )
}

/** The class bar of the page: class, disruption and risk. One button, which explains them. */
@Composable
internal fun ClassTiles(acs: Acs, onExplain: () -> Unit, modifier: Modifier = Modifier) {
    val said = said(acs)
    val explain = stringResource(R.string.threat_assessment)
    val name = className(acs.label)
    val scales = scaleLines(acs).map { Triple(it.tile, it.value, it.step) }
    val classTile = @Composable { tile: Modifier ->
        Row(tile.background(acs.containment.fill, Tile).padding(TilePadding), Arrangement.spacedBy(SymbolGap), Alignment.CenterVertically) {
            Icon(painterResource(acs.containment.symbol), null, Modifier.size(SymbolSize), OnClassColor)
            Named(stringResource(R.string.class_tile), name, OnClassColor)
        }
    }
    val scaleTiles = @Composable { tile: Modifier -> scales.forEach { (label, value, step) -> Scale(label, value, step, tile) } }
    val button = modifier.fillMaxWidth().heightIn(
        min = 48.dp,
    ).clip(Tile).clickable(role = Role.Button, onClickLabel = explain, onClick = onExplain)
        .clearAndSetSemantics { contentDescription = "$said. $explain" }
    BoxWithConstraints(button) {
        // Each tile needs room for its longest word: no word is broken.
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        fun widest(vararg words: Pair<String, TextStyle>) = with(density) {
            words.maxOf { (text, style) -> text.split(' ').maxOf { measurer.measure(it, style, softWrap = false).size.width } }.toDp()
        }
        val classNeeds =
            TilePadding * 2 + SymbolSize + SymbolGap + widest(stringResource(R.string.class_tile) to LabelStyle, name to ValueStyle)
        val scaleNeeds =
            scales.maxOfOrNull { (label, value) -> TilePadding * 2 + maxOf(MeterWidth, widest(label to LabelStyle, value to ValueStyle)) }
                ?: 0.dp
        val share = (maxWidth - TileGap * scales.size) / (scales.size + 1)
        val pairShare = (maxWidth - TileGap * (scales.size - 1).coerceAtLeast(0)) / scales.size.coerceAtLeast(1)
        when {
            classNeeds <= share && scaleNeeds <= share -> Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(TileGap)) {
                classTile(Modifier.weight(1f).fillMaxHeight())
                scaleTiles(Modifier.weight(1f).fillMaxHeight())
            }

            scaleNeeds <= pairShare -> Column(verticalArrangement = Arrangement.spacedBy(TileGap)) {
                classTile(Modifier.fillMaxWidth())
                if (scales.isNotEmpty()) {
                    Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(TileGap)) {
                        scaleTiles(Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }

            else -> Column(verticalArrangement = Arrangement.spacedBy(TileGap)) {
                classTile(Modifier.fillMaxWidth())
                scaleTiles(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Scale(name: String, value: String, step: Int?, modifier: Modifier) {
    Column(modifier.background(MaterialTheme.colorScheme.surfaceContainer, Tile).padding(TilePadding), Arrangement.spacedBy(6.dp)) {
        Named(name, value, MaterialTheme.colorScheme.onSurface)
        // A scale of the page's own has no steps to fill.
        if (step != null) Meter(step, MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun Named(name: String, value: String, color: Color) = Column {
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

/** What a screen reader says for the tiles. */
@Composable
private fun said(acs: Acs) = (
    listOf("${stringResource(R.string.class_tile).lowercase().replaceFirstChar { it.uppercase() }}: ${className(acs.label)}") +
        scaleLines(acs).map { it.said }

    ).joinToString(". ")

private val Tile = RoundedCornerShape(6.dp)
private val TilePadding = 12.dp
private val TileGap = 6.dp
private val SymbolSize = 26.dp
private val SymbolGap = 10.dp
private val MeterWidth = 58.dp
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
