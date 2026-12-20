package app.redacted.reader.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R

/** Where in the file the reader is. It comes when they look back or jump, and goes when they read on. */
@Composable
internal fun PlaceBar(section: String, minutesLeft: Int, onOutline: () -> Unit) = Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
    Row(Modifier.padding(start = 24.dp, end = 12.dp, top = 6.dp, bottom = 6.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(section, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.minutes_left, minutesLeft),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
        TextButton(onOutline, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.outline), color = MaterialTheme.colorScheme.onSurface) }
    }
}

/** Room the button takes, so nothing at the end stays under it. */
internal val BacktrackHeight = 72.dp

/** Back to where the last jump started. */
@Composable
internal fun BacktrackButton(onClick: () -> Unit) =
    Button(onClick, Modifier.padding(12.dp).heightIn(min = 48.dp), shape = RoundedCornerShape(6.dp)) {
        Icon(painterResource(R.drawable.ic_return), null, Modifier.padding(end = 8.dp).size(18.dp))
        Text(stringResource(R.string.backtrack))
    }
