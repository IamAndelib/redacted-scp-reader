package app.redacted.reader.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont
import app.redacted.reader.designsystem.TextSize
import app.redacted.reader.model.Block
import kotlinx.coroutines.launch

/** Where one part of a file ends and the next begins; for one that didn't come, that it is missing and a way to ask again. */
@Composable
internal fun PartLine(part: Block.Part, onRetrieve: suspend () -> Unit, modifier: Modifier = Modifier) {
    if (!part.missing) return Named(stringResource(R.string.part_of, part.number, part.of), modifier)
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Named(stringResource(R.string.part_missing, part.number))
        // The button keeps its place, so the page doesn't move while the wiki is asked.
        TextAction(stringResource(if (asking) R.string.retrieving else R.string.try_again), {
            if (!asking) {
                asking = true
                scope.launch {
                    onRetrieve()
                    asking = false
                }
            }
        })
    }
}

@Composable
private fun Named(name: String, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().padding(vertical = 12.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    val line = MaterialTheme.colorScheme.outlineVariant
    HorizontalDivider(Modifier.weight(1f), color = line)
    Text(
        name,
        Modifier.semantics { heading() },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontFamily = FactFont,
        fontSize = TextSize.FINE,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
        textAlign = TextAlign.Center,
    )
    HorizontalDivider(Modifier.weight(1f), color = line)
}
