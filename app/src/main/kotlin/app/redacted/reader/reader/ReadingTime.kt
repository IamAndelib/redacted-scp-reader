package app.redacted.reader.reader

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.redacted.reader.R

private const val HOUR = 60

/** A reading time as people say it: "9 min", "2 h", "7 h 15 min". */
@Composable
internal fun readingTime(minutes: Int): String = when {
    minutes < HOUR -> stringResource(R.string.minutes, minutes)
    minutes % HOUR == 0 -> stringResource(R.string.hours, minutes / HOUR)
    else -> stringResource(R.string.hours_minutes, minutes / HOUR, minutes % HOUR)
}
