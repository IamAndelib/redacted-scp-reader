package app.redacted.reader.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.redacted.reader.R

/** In place of the text when the file could not be fetched. */
@Composable
internal fun ReadingProblem(kind: ProblemKind, onBack: () -> Unit, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Text(stringResource(kind.message), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        if (kind == ProblemKind.NOT_FOUND) {
            Button(onBack) { Text(stringResource(R.string.back)) }
        } else {
            Button(onRetry) { Text(stringResource(R.string.try_again)) }
        }
    }
}
