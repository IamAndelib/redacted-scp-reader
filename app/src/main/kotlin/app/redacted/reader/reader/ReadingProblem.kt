package app.redacted.reader.reader

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.FactFont

/** In place of the text when the file could not be fetched. */
@Composable
internal fun ReadingProblem(kind: ProblemKind, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Stamp(stringResource(kind.stamp), MaterialTheme.colorScheme.error)
        Text(stringResource(kind.message), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        // The way back is the arrow at the top; a button only where there is something to retry.
        if (kind != ProblemKind.NOT_FOUND) Button(onRetry, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.try_again)) }
    }
}

/**
 * A rubber stamp: typewriter capitals in a frame of the same ink, set a little askew. [small] for one inside a card or
 * a sheet (NOTE NOT ON FILE), where it names a missing piece, not the whole screen's state.
 */
@Composable
internal fun Stamp(words: String, ink: Color, modifier: Modifier = Modifier, small: Boolean = false) = Text(
    words,
    modifier.rotate(if (small) -1.5f else -3f)
        .border(if (small) 1.5.dp else 2.dp, ink, RoundedCornerShape(3.dp))
        .padding(horizontal = if (small) 7.dp else 8.dp, vertical = 3.dp)
        .then(if (small) Modifier else Modifier.semantics { heading() }),
    color = ink,
    fontFamily = FactFont,
    fontWeight = FontWeight.Bold,
    fontSize = if (small) 10.5.sp else 13.sp,
    letterSpacing = if (small) 1.3.sp else 1.2.sp,
)
