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
import app.redacted.reader.liesLow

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
        val low = liesLow()
        Row(
            Modifier.padding(start = 24.dp, end = 12.dp, top = if (low) 0.dp else 10.dp, bottom = if (low) 0.dp else 14.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            if (low) {
                Row(Modifier.weight(1f), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    SectionName(section, Modifier.weight(1f, fill = false))
                    MinutesLeft(minutesLeft)
                }
            } else {
                Column(Modifier.weight(1f)) {
                    SectionName(section)
                    MinutesLeft(minutesLeft)
                }
            }
            TextAction(stringResource(R.string.outline), onOutline)
        }
    }
}

@Composable
private fun SectionName(name: String, modifier: Modifier = Modifier) = Text(
    name,
    modifier,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    fontWeight = FontWeight.SemiBold,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
)

@Composable
private fun MinutesLeft(minutes: Int) = Text(
    stringResource(R.string.minutes_left, readingTime(minutes)),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontSize = 13.sp,
    lineHeight = 18.sp,
)

/** Draws [color] on below, as far as the page keeps clear of Android's bar and the screen's corners. */
@Composable
internal fun Modifier.reachesDown(color: Color): Modifier {
    val below = WindowInsets.safeDrawing.getBottom(LocalDensity.current).toFloat()
    return drawBehind { drawRect(color, Offset(0f, size.height), Size(size.width, below)) }
}

/** Room the bar takes, so nothing at the end stays under it. */
internal val PlaceBarHeight = 72.dp

/** Room the button takes, so nothing at the end stays under it. */
internal val BacktrackHeight = 72.dp

/** Back to where the last jump started. */
@Composable
internal fun BacktrackButton(onClick: () -> Unit) =
    Button(onClick, Modifier.padding(12.dp).heightIn(min = 48.dp), shape = RoundedCornerShape(6.dp)) {
        Glyph(Glyphs.RETURN, null, Modifier.padding(end = 8.dp), size = 18.dp)
        Text(stringResource(R.string.backtrack))
    }
