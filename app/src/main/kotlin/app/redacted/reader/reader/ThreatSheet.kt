package app.redacted.reader.reader

import androidx.annotation.StringRes
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import app.redacted.reader.designsystem.rungColors
import app.redacted.reader.designsystem.symbol
import app.redacted.reader.model.Acs
import app.redacted.reader.model.DisruptionClass
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.RiskClass
import kotlinx.coroutines.launch

/** Comes up from below when the class bar is tapped: the class, and disruption and risk as ladders. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ThreatCard(acs: Acs, onClose: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onClose,
        sheetState = sheet,
        shape = Rounding.Sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        dragHandle = null,
    ) {
        ThreatContent(acs) { scope.launch { sheet.hide() }.invokeOnCompletion { onClose() } }
    }
}

/** What the threat card shows, apart from the sheet it lies on. */
@Composable
internal fun ThreatContent(acs: Acs, onClose: () -> Unit) = Box(Modifier.fillMaxWidth()) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(20.dp)) {
        Text(
            stringResource(R.string.threat_assessment).uppercase(),
            Modifier.padding(end = 36.dp).semantics { heading() },
            color = MaterialTheme.colorScheme.primary,
            fontFamily = FactFont,
            fontSize = TextSize.FINE,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
        )
        Explained({
            Box(Modifier.size(40.dp).background(acs.containment.fill, Rounding.Piece), Alignment.Center) {
                Icon(painterResource(acs.containment.symbol), null, Modifier.size(24.dp), OnClassColor)
            }
        }, className(acs.label), stringResource(acs.containment.outlook))
        val disruption = stringResource(R.string.disruption)
        val risk = stringResource(R.string.risk)
        val level = acs.disruption
        if (level != null || acs.disruptionName != null) SheetLine()
        if (level != null) {
            Ladder(disruption, DisruptionClass.entries.map { it.title to it.meaning }, level.ordinal + 1)
        } else {
            acs.disruptionName?.let { OwnScale(disruption, it) }
        }
        val harm = acs.risk
        if (harm != null || acs.riskName != null) SheetLine()
        if (harm != null) {
            Ladder(risk, RiskClass.entries.map { it.title to it.meaning }, harm.ordinal + 1)
        } else {
            acs.riskName?.let { OwnScale(risk, it) }
        }
    }
    IconButton(onClose, Modifier.align(Alignment.TopEnd).padding(8.dp).size(48.dp)) {
        Glyph(Glyphs.CLOSE, stringResource(R.string.close))
    }
}

/**
 * A scale as five named steps: the file's step [at] (1 to 5) at full strength, those below half lit, those above dark,
 * and under them what a step means. A tap on another step says what that one means.
 */
@Composable
private fun Ladder(name: String, steps: List<Pair<Int, Int>>, at: Int) {
    var shown by rememberSaveable(at) { mutableIntStateOf(at) }
    val titles = steps.map { stringResource(it.first) }
    val meanings = steps.map { stringResource(it.second) }
    val said = stringResource(R.string.level_of, name, titles[at - 1], at)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics {
                heading()
                contentDescription = said
            },
        ) {
            Text(
                name.uppercase(),
                Modifier.weight(1f),
                fontFamily = FactFont,
                fontSize = TextSize.FINE,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
            Text(
                stringResource(R.string.step_of, at),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FactFont,
                fontSize = TextSize.FINE,
            )
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(3.dp)) {
            titles.forEachIndexed { index, title ->
                val step = index + 1
                Rung(title, step, at, chosen = step == shown, Modifier.weight(1f)) { shown = step }
            }
        }
        Text(
            if (shown == at) meanings[at - 1] else stringResource(R.string.step_meaning, titles[shown - 1], meanings[shown - 1]),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = TextSize.PLAIN,
            lineHeight = 20.sp,
        )
    }
}

/** One step of a ladder, a finger high. Its name in capitals is drawn; a screen reader hears it with its place. */
@Composable
private fun Rung(title: String, step: Int, at: Int, chosen: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val (behind, words) = rungColors(step, at, MaterialTheme.colorScheme)
    val said = stringResource(R.string.step_said, title, step)
    val shape = Rounding.Piece
    // The whole finger-high box takes the touch; the tint shows on the chip alone.
    val press = remember { MutableInteractionSource() }
    Box(
        modifier.heightIn(min = 48.dp).selectable(chosen, press, indication = null, role = Role.Button, onClick = onTap)
            .semantics { contentDescription = said },
        Alignment.Center,
    ) {
        // The other steps' words are marked when chosen; the file's own step stands out already.
        val mark = if (chosen && step != at) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, shape) else Modifier
        val chip = Modifier.fillMaxWidth().height(
            34.dp,
        ).clip(shape).background(behind).then(mark).indication(press, LocalIndication.current)
        Box(chip.padding(horizontal = 2.dp), Alignment.Center) {
            // In dp: five steps share the width, whatever the text size; the name is also in the line below and spoken.
            val (smallest, largest) = with(LocalDensity.current) { 6.dp.toSp() to 10.dp.toSp() }
            Text(
                title.uppercase(),
                Modifier.clearAndSetSemantics {},
                color = words,
                fontFamily = FactFont,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(smallest, largest, 0.5.sp),
            )
        }
    }
}

/** A scale the page made up has no steps: its word, and that it is the page's own. */
@Composable
private fun OwnScale(name: String, value: String) =
    Explained({ Step("?") }, stringResource(R.string.scale_named, name, value), stringResource(R.string.scale_own))

@Composable
private fun Explained(sign: @Composable () -> Unit, name: String, about: String) =
    Row(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(14.dp)) {
        Box(Modifier.clearAndSetSemantics {}) { sign() }
        Column {
            Text(name, fontSize = TextSize.NAME, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
            Text(about, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = TextSize.PLAIN, lineHeight = 20.sp)
        }
    }

@Composable
private fun Step(step: String) = Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.primary, Rounding.Piece), Alignment.Center) {
    Text(
        step,
        color = MaterialTheme.colorScheme.onPrimary,
        fontFamily = FactFont,
        fontSize = TextSize.STORY,
        fontWeight = FontWeight.Bold,
    )
}

/** What containing a class takes, in the archive's words. */
@get:StringRes
private val ObjectClass.outlook: Int
    get() = when (this) {
        ObjectClass.SAFE -> R.string.outlook_safe
        ObjectClass.EUCLID -> R.string.outlook_euclid
        ObjectClass.KETER -> R.string.outlook_keter
        ObjectClass.THAUMIEL -> R.string.outlook_thaumiel
        ObjectClass.APOLLYON -> R.string.outlook_apollyon
        ObjectClass.ARCHON -> R.string.outlook_archon
        ObjectClass.NEUTRALIZED -> R.string.outlook_neutralized
        ObjectClass.EXPLAINED -> R.string.outlook_explained
        ObjectClass.PENDING -> R.string.outlook_pending
        ObjectClass.ESOTERIC -> R.string.outlook_esoteric
    }

/** What a breach at a level would reach. */
@get:StringRes
private val DisruptionClass.meaning: Int
    get() = when (this) {
        DisruptionClass.DARK -> R.string.meaning_dark
        DisruptionClass.VLAM -> R.string.meaning_vlam
        DisruptionClass.KENEQ -> R.string.meaning_keneq
        DisruptionClass.EKHI -> R.string.meaning_ekhi
        DisruptionClass.AMIDA -> R.string.meaning_amida
    }

/** What a level of risk does to personnel. */
@get:StringRes
private val RiskClass.meaning: Int
    get() = when (this) {
        RiskClass.NOTICE -> R.string.meaning_notice
        RiskClass.CAUTION -> R.string.meaning_caution
        RiskClass.WARNING -> R.string.meaning_warning
        RiskClass.DANGER -> R.string.meaning_danger
        RiskClass.CRITICAL -> R.string.meaning_critical
    }
