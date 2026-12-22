package app.redacted.reader

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp

/** Android's own line between a phone lying sideways and anything with room above and below. */
private val Low = 480.dp

/** Whether the window has little height, as a phone lying sideways: bars then go to the side or get slimmer. */
@Composable
internal fun liesLow(): Boolean = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() < Low }
