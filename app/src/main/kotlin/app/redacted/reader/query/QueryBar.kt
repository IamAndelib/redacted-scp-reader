package app.redacted.reader.query

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs
import app.redacted.reader.designsystem.Rounding
import app.redacted.reader.designsystem.TextSize

internal val QueryShape = Rounding.Card

/** Looks like a field, and opens the screen that has one. */
@Composable
fun QueryBar(onQuery: () -> Unit, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().clip(QueryShape).background(MaterialTheme.colorScheme.surfaceContainer)
        .border(1.dp, MaterialTheme.colorScheme.outline, QueryShape)
        .clickable(role = Role.Button, onClick = onQuery).heightIn(min = 50.dp).padding(horizontal = 15.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically,
) {
    Glyph(Glyphs.SEARCH, null, color = MaterialTheme.colorScheme.onSurface)
    Text(
        stringResource(R.string.query),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = TextSize.NAME,
        lineHeight = 22.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
