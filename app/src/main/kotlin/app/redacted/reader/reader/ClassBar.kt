package app.redacted.reader.reader

import androidx.annotation.StringRes
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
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
import app.redacted.reader.designsystem.OnClassColor
import app.redacted.reader.designsystem.fill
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
    if (explained) DangerCard(acs) { explained = false }
}

/** Disruption or risk as the tiles and the card show it. [step] is null for a scale the page made up. */
private class ScaleLine(val tile: String, val said: String, val value: String, val step: Int?, val about: String)

@Composable
private fun scaleLines(acs: Acs): List<ScaleLine> {
    @Composable
    fun line(tile: Int, kind: Int, known: Pair<Int, Int>?, step: Int?, written: String?): ScaleLine? {
        val value = known?.let { stringResource(it.first) } ?: written ?: return null
        val name = stringResource(kind)
        return ScaleLine(
            stringResource(tile),
            if (step != null) stringResource(R.string.level_of, name, value, step) else stringResource(R.string.scale_named, name, value),
            value,
            step,
            known?.let { stringResource(it.second) } ?: stringResource(R.string.scale_own),
        )
    }
    return listOfNotNull(
        line(R.string.disruption_tile, R.string.disruption, acs.disruption?.let { it.title to it.about }, acs.disruption?.let { it.ordinal + 1 }, acs.disruptionName),
        line(R.string.risk_tile, R.string.risk, acs.risk?.let { it.title to it.about }, acs.risk?.let { it.ordinal + 1 }, acs.riskName),
    )
}

/** The class bar of the page: class, disruption and risk. One button, which explains them. */
@Composable
internal fun ClassTiles(acs: Acs, onExplain: () -> Unit, modifier: Modifier = Modifier) {
    val said = said(acs)
    val explain = stringResource(R.string.how_dangerous)
    val name = className(acs.label)
    val scales = scaleLines(acs).map { Triple(it.tile, it.value, it.step) }
    val classTile = @Composable { tile: Modifier ->
        Row(tile.background(acs.containment.fill, Tile).padding(TilePadding), Arrangement.spacedBy(SymbolGap), Alignment.CenterVertically) {
            Icon(painterResource(acs.containment.symbol), null, Modifier.size(SymbolSize), OnClassColor)
            Named(stringResource(R.string.class_tile), name, OnClassColor)
        }
    }
    val scaleTiles = @Composable { tile: Modifier -> scales.forEach { (label, value, step) -> Scale(label, value, step, tile) } }
    val button = modifier.fillMaxWidth().heightIn(min = 48.dp).clip(Tile).clickable(role = Role.Button, onClickLabel = explain, onClick = onExplain)
        .clearAndSetSemantics { contentDescription = "$said. $explain" }
    BoxWithConstraints(button) {
        // Each tile needs room for its longest word: no word is broken.
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        fun widest(vararg words: Pair<String, TextStyle>) = with(density) {
            words.maxOf { (text, style) -> text.split(' ').maxOf { measurer.measure(it, style, softWrap = false).size.width } }.toDp()
        }
        val classNeeds = TilePadding * 2 + SymbolSize + SymbolGap + widest(stringResource(R.string.class_tile) to LabelStyle, name to ValueStyle)
        val scaleNeeds = scales.maxOfOrNull { (label, value) -> TilePadding * 2 + maxOf(MeterWidth, widest(label to LabelStyle, value to ValueStyle)) } ?: 0.dp
        val share = (maxWidth - TileGap * scales.size) / (scales.size + 1)
        val pairShare = (maxWidth - TileGap * (scales.size - 1).coerceAtLeast(0)) / scales.size.coerceAtLeast(1)
        when {
            classNeeds <= share && scaleNeeds <= share -> Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(TileGap)) {
                classTile(Modifier.weight(1f).fillMaxHeight())
                scaleTiles(Modifier.weight(1f).fillMaxHeight())
            }
            scaleNeeds <= pairShare -> Column(verticalArrangement = Arrangement.spacedBy(TileGap)) {
                classTile(Modifier.fillMaxWidth())
                if (scales.isNotEmpty()) Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(TileGap)) { scaleTiles(Modifier.weight(1f).fillMaxHeight()) }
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
        if (step != null) Meter(step, MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun Named(name: String, value: String, color: Color) = Column {
    Text(name, color = color.copy(alpha = 0.8f), style = LabelStyle)
    Text(value, color = color, style = ValueStyle)
}

/** Five squares, the first [step] filled. Never the only clue: the name of the step is always written next to it. */
@Composable
internal fun Meter(step: Int, color: Color, modifier: Modifier = Modifier, square: Dp = 10.dp) {
    Row(modifier, Arrangement.spacedBy(2.dp)) {
        repeat(5) { at ->
            val shape = Modifier.size(square)
            Box(if (at < step) shape.background(color) else shape.border(1.dp, color))
        }
    }
}

/** What a screen reader says for the tiles. */
@Composable
private fun said(acs: Acs) = (
    listOf("${stringResource(R.string.class_tile).lowercase().replaceFirstChar { it.uppercase() }}: ${className(acs.label)}") +
        scaleLines(acs).map { it.said }
    
).joinToString(". ")

/** Comes up from below when the tiles are tapped: each part of the bar in one line. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DangerCard(acs: Acs, onClose: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onClose,
        sheetState = sheet,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        dragHandle = null,
    ) {
        DangerContent(acs) { scope.launch { sheet.hide() }.invokeOnCompletion { onClose() } }
    }
}

/** What the class bar's card shows, apart from the sheet it lies on. */
@Composable
internal fun DangerContent(acs: Acs, onClose: () -> Unit) = Box(Modifier.fillMaxWidth()) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(18.dp)) {
        Column(Modifier.padding(end = 36.dp)) {
            Text(
                stringResource(R.string.class_bar),
                color = MaterialTheme.colorScheme.primary,
                fontFamily = FactFont,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
            )
            Text(
                stringResource(R.string.how_dangerous),
                Modifier.semantics { heading() },
                fontFamily = BookFont,
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Explained({
            Box(Modifier.size(40.dp).background(acs.containment.fill, RoundedCornerShape(4.dp)), Alignment.Center) {
                Icon(painterResource(acs.containment.symbol), null, Modifier.size(24.dp), OnClassColor)
            }
        }, className(acs.label), stringResource(acs.containment.about))
        scaleLines(acs).forEach { Explained({ Step(it.step?.toString() ?: "?") }, it.said, it.about) }
    }
    IconButton(onClose, Modifier.align(Alignment.TopEnd).padding(8.dp).size(48.dp)) {
        Glyph(Glyphs.CLOSE, stringResource(R.string.close))
    }
}

@Composable
private fun Explained(sign: @Composable () -> Unit, name: String, about: String) =
    Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(14.dp)) {
        Box(Modifier.clearAndSetSemantics {}) { sign() }
        Column {
            Text(name, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
            Text(about, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }

@Composable
private fun Step(step: String) = Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)), Alignment.Center) {
    Text(step, color = MaterialTheme.colorScheme.onPrimary, fontFamily = FactFont, fontSize = 18.sp, fontWeight = FontWeight.Bold)
}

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
private val DisruptionClass.about: Int
    get() = when (this) {
        DisruptionClass.DARK -> R.string.about_dark
        DisruptionClass.VLAM -> R.string.about_vlam
        DisruptionClass.KENEQ -> R.string.about_keneq
        DisruptionClass.EKHI -> R.string.about_ekhi
        DisruptionClass.AMIDA -> R.string.about_amida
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

@get:StringRes
private val RiskClass.about: Int
    get() = when (this) {
        RiskClass.NOTICE -> R.string.about_notice
        RiskClass.CAUTION -> R.string.about_caution
        RiskClass.WARNING -> R.string.about_warning
        RiskClass.DANGER -> R.string.about_danger
        RiskClass.CRITICAL -> R.string.about_critical
    }
