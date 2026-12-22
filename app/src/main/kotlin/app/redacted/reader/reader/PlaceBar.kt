package app.redacted.reader.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redacted.reader.R
import app.redacted.reader.designsystem.Glyph
import app.redacted.reader.designsystem.Glyphs

/**
 * Where in the file the reader is. It comes when they look back or jump, and goes when they read on. A hairline sets it
 * apart from the text; its color goes on under Android's own bar, so no text shows below it.
 */
@Composable
internal fun PlaceBar(section: String, minutesLeft: Int, onOutline: () -> Unit) = Surface(
    Modifier.reachesDown(MaterialTheme.colorScheme.surfaceContainer).fillMaxWidth().testTag("place-bar"),
    color = MaterialTheme.colorScheme.surfaceContainer,
) {
    Column {
        HorizontalDivider(Modifier.testTag("place-line"), 1.dp, MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.padding(start = 24.dp, end = 12.dp, top = 10.dp, bottom = 14.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    section,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.minutes_left, minutesLeft),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
            TextAction(stringResource(R.string.outline), onOutline)
        }
    }
}

/** Draws [color] on below, as far as the page keeps clear of Android's bar and the screen's corners. */
@Composable
internal fun Modifier.reachesDown(color: Color): Modifier {
    val below = WindowInsets.safeDrawing.getBottom(LocalDensity.current).toFloat()
    return drawBehind { drawRect(color, Offset(0f, size.height), Size(size.width, below)) }
}

/** Room the button takes, so nothing at the end stays under it. */
internal val BacktrackHeight = 72.dp

/** Back to where the last jump started. */
@Composable
internal fun BacktrackButton(onClick: () -> Unit) =
    Button(onClick, Modifier.padding(12.dp).heightIn(min = 48.dp), shape = RoundedCornerShape(6.dp)) {
        Glyph(Glyphs.RETURN, null, Modifier.padding(end = 8.dp), size = 18.dp)
        Text(stringResource(R.string.backtrack))
    }
