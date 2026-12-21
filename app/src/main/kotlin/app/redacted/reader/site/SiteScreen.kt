package app.redacted.reader.site

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.redacted.reader.R

/** A draft, apart from the query field. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SiteScreen(onOpen: (slug: String) -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        // Just above the keys while they are up.
        val keys = WindowInsets.isImeVisible
        Column(Modifier.safeDrawingPadding().padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = if (keys) 12.dp else 24.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Text(
                    stringResource(R.string.app_name),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    stringResource(R.string.site_draft),
                    Modifier.padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            QueryField(onOpen, Modifier.fillMaxWidth())
        }
    }
}
