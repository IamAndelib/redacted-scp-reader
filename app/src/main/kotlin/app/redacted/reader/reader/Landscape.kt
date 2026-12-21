package app.redacted.reader.reader

import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalConfiguration

/** Narrower than this at its narrowest, a screen is a phone's: wider ones are tablets and unfolded phones. */
private const val TABLET_DP = 600

/**
 * While this is shown on a phone, the window is landscape and follows the phone between its two sides, also with
 * auto-rotate off; on leaving, it gets back the way up it had. The system's swipes then lie where the reader sees the
 * sides, which a picture drawn turned in an upright window can't give. A tablet keeps its way up: there is room
 * already, and Android 16 ignores the request there.
 */
@Composable
internal fun Landscape() {
    val activity = LocalActivity.current ?: return
    val phone = LocalConfiguration.current.smallestScreenWidthDp < TABLET_DP
    DisposableEffect(activity, phone) {
        if (!phone) return@DisposableEffect onDispose {}
        val before = activity.requestedOrientation
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose { activity.requestedOrientation = before }
    }
}
