package app.redacted.reader.reader

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Where the kind of thing changes on a sheet. Stronger than on a page, because the sheet's ground is lighter. */
@Composable
internal fun SheetLine(modifier: Modifier = Modifier) =
    HorizontalDivider(modifier, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
