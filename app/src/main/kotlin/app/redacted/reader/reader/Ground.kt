package app.redacted.reader.reader

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import app.redacted.reader.designsystem.warningGround

/** What the blocks here sit on, when it isn't the page: a fold's card. Tabs take their colors from it. */
internal val LocalGround = compositionLocalOf { Color.Unspecified }

/** What the blocks here sit on: a fold's card, or else the page. */
@Composable
@ReadOnlyComposable
internal fun ground(): Color = LocalGround.current.takeOrElse { MaterialTheme.colorScheme.background }

/** A fold's card: its page's card, or with a trace of rust when it warns. */
@Composable
@ReadOnlyComposable
internal fun foldGround(warns: Boolean): Color = if (warns) warningGround() else MaterialTheme.colorScheme.surfaceContainer
