package app.redacted.reader.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.model.Block
import app.redacted.reader.original.LiveStage

/** A program of the author's: a card that says it sleeps, and after a tap the program itself in the card's place. */
@Composable
internal fun LiveCard(live: Block.Live, actions: BlockActions, modifier: Modifier = Modifier) {
    var active by rememberSaveable { mutableStateOf(false) }
    var lost by rememberSaveable { mutableStateOf(false) }
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(cardGround())) {
        when {
            lost -> CannotShow({ lost = false }, onOriginal = { actions.onOpenOriginal(live.frame) })
            active -> LiveStage(live.frame, actions.onLink, onLost = { lost = true })
            else -> Dormant { active = true }
        }
    }
}

@Composable
private fun Dormant(onActivate: () -> Unit) = Column(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 26.dp),
    Arrangement.spacedBy(10.dp),
    Alignment.CenterHorizontally,
) {
    Text(
        stringResource(R.string.live),
        Modifier.semantics { heading() },
        fontFamily = FactFont,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
        textAlign = TextAlign.Center,
    )
    Text(
        stringResource(R.string.live_why),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
    )
    // In line: the space under the word is then as high as the space over the title.
    TextAction(stringResource(R.string.activate), onActivate, inLine = true)
}
